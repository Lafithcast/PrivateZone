package PrivateZone.PrivateZone.service.impl;

import PrivateZone.PrivateZone.domain.Colaborador;
import PrivateZone.PrivateZone.domain.TokenRecuperacion;
import PrivateZone.PrivateZone.repository.ColaboradorRepository;
import PrivateZone.PrivateZone.repository.TokenRecuperacionRepository;
import PrivateZone.PrivateZone.service.RecuperacionService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RecuperacionServiceImpl implements RecuperacionService {

    private static final Logger log = LoggerFactory.getLogger(RecuperacionServiceImpl.class);

    private static final int MINUTOS_RECUPERACION = 60;
    private static final int HORAS_INVITACION = 72;
    private static final SecureRandom ALEATORIO = new SecureRandom();

    private final ColaboradorRepository colaboradorRepository;
    private final TokenRecuperacionRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final MessageSource messageSource;
    private final ObjectProvider<JavaMailSender> mailSender;
    private final String baseUrl;
    private final String remitente;

    public RecuperacionServiceImpl(ColaboradorRepository colaboradorRepository,
            TokenRecuperacionRepository tokenRepository,
            PasswordEncoder passwordEncoder,
            MessageSource messageSource,
            ObjectProvider<JavaMailSender> mailSender,
            @Value("${app.base-url:http://localhost:8086}") String baseUrl,
            @Value("${app.mail.from:no-reply@privatezone.cr}") String remitente) {
        this.colaboradorRepository = colaboradorRepository;
        this.tokenRepository = tokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.messageSource = messageSource;
        this.mailSender = mailSender;
        this.baseUrl = baseUrl;
        this.remitente = remitente;
    }

    @Override
    @Transactional
    public void solicitarRecuperacion(String correo) {
        if (correo == null || correo.isBlank()) {
            return;
        }
        Optional<Colaborador> encontrado = colaboradorRepository.findByCorreo(correo.trim());
        if (encontrado.isEmpty()) {
            return;
        }
        Colaborador c = encontrado.get();
        boolean conAcceso = c.getPassword() != null && !c.getPassword().isBlank()
                && c.getRol() != null && "ACTIVO".equals(c.getEstado());
        if (!conAcceso) {
            return;
        }
        String token = crearToken(c, TokenRecuperacion.RECUPERACION, LocalDateTime.now().plusMinutes(MINUTOS_RECUPERACION));
        enviarCorreo(c, token, false);
    }

    @Override
    @Transactional
    public void enviarInvitacion(Colaborador colaborador) {
        if (colaborador.getCorreo() == null || colaborador.getCorreo().isBlank()) {
            return;
        }
        String token = crearToken(colaborador, TokenRecuperacion.INVITACION, LocalDateTime.now().plusHours(HORAS_INVITACION));
        enviarCorreo(colaborador, token, true);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean tokenValido(String token) {
        return buscarVigente(token).isPresent();
    }

    @Override
    @Transactional
    public boolean restablecer(String token, String password) {
        Optional<TokenRecuperacion> vigente = buscarVigente(token);
        if (vigente.isEmpty()) {
            return false;
        }
        TokenRecuperacion t = vigente.get();
        Colaborador c = t.getColaborador();
        c.setPassword(passwordEncoder.encode(password));
        colaboradorRepository.save(c);
        t.setUsado(true);
        tokenRepository.save(t);
        // cualquier otro enlace pendiente de esta persona también deja de servir
        tokenRepository.marcarUsadosPorColaborador(c.getId());
        return true;
    }

    // ---------- apoyo ----------

    private Optional<TokenRecuperacion> buscarVigente(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        return tokenRepository.findByTokenHash(hash(token.trim()))
                .filter(t -> !t.isUsado() && t.getExpiraEn().isAfter(LocalDateTime.now()));
    }

    private String crearToken(Colaborador c, String tipo, LocalDateTime expira) {
        tokenRepository.marcarUsadosPorColaborador(c.getId());
        byte[] bytes = new byte[32];
        ALEATORIO.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        TokenRecuperacion t = new TokenRecuperacion();
        t.setColaborador(c);
        t.setTokenHash(hash(token));
        t.setTipo(tipo);
        t.setCreadoEn(LocalDateTime.now());
        t.setExpiraEn(expira);
        tokenRepository.save(t);
        return token;
    }

    private void enviarCorreo(Colaborador c, String token, boolean invitacion) {
        Locale locale = LocaleContextHolder.getLocale();
        String url = baseUrl + "/recuperar/restablecer?token=" + token;
        String vigencia = invitacion ? HORAS_INVITACION + " h" : MINUTOS_RECUPERACION + " min";
        String clave = invitacion ? "mail.invitacion" : "mail.recuperar";
        String asunto = messageSource.getMessage(clave + ".asunto", null, locale);
        String cuerpo = messageSource.getMessage(clave + ".cuerpo", new Object[] {c.getNombre(), url, vigencia}, locale);

        JavaMailSender sender = mailSender.getIfAvailable();
        if (sender == null) {
            // sin servidor de correo configurado (spring.mail.host) el enlace queda en la consola, solo para desarrollo
            log.warn("Correo no configurado. Enlace para {}: {}", c.getCorreo(), url);
            return;
        }
        try {
            SimpleMailMessage mensaje = new SimpleMailMessage();
            mensaje.setFrom(remitente);
            mensaje.setTo(c.getCorreo());
            mensaje.setSubject(asunto);
            mensaje.setText(cuerpo);
            sender.send(mensaje);
        } catch (Exception e) {
            log.error("No se pudo enviar el correo a {}: {}", c.getCorreo(), e.getMessage());
        }
    }

    private static String hash(String token) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
