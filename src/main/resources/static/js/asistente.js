// chat del asistente virtual del Salón. Los mensajes se insertan siempre con textContent: nunca se interpreta HTML.
(function () {
    var raiz = document.getElementById('pzAsistente');
    if (!raiz) { return; }

    var boton = document.getElementById('pzAsistBoton');
    var panel = document.getElementById('pzAsistPanel');
    var cerrar = document.getElementById('pzAsistCerrar');
    var mensajes = document.getElementById('pzAsistMensajes');
    var formulario = document.getElementById('pzAsistForm');
    var entrada = document.getElementById('pzAsistEntrada');
    var enviar = document.getElementById('pzAsistEnviar');
    var sugerencias = document.getElementById('pzAsistSugerencias');

    var url = raiz.getAttribute('data-url');
    var urlToken = raiz.getAttribute('data-url-token');
    // el token CSRF se pide al servidor la primera vez que se necesita
    var csrf = null;
    var textoError = raiz.getAttribute('data-texto-error');
    var textoEscribiendo = raiz.getAttribute('data-texto-escribiendo');
    // un solo pedido en vuelo a la vez
    var enVuelo = false;

    function abrir(abierto) {
        panel.hidden = !abierto;
        boton.setAttribute('aria-expanded', abierto ? 'true' : 'false');
        if (abierto && !entrada.disabled) { entrada.focus(); }
        if (!abierto) { boton.focus(); }
    }

    function agregar(texto, clase) {
        var burbuja = document.createElement('div');
        burbuja.className = 'pz-asist-msg ' + clase;
        burbuja.textContent = texto;
        mensajes.appendChild(burbuja);
        mensajes.scrollTop = mensajes.scrollHeight;
        return burbuja;
    }

    function ocupado(estado) {
        enVuelo = estado;
        entrada.disabled = estado || entrada.hasAttribute('data-bloqueado');
        enviar.disabled = estado || entrada.hasAttribute('data-bloqueado');
    }

    function mandar(texto) {
        texto = (texto || '').trim();
        if (!texto || enVuelo) { return; }
        if (sugerencias) { sugerencias.remove(); sugerencias = null; }
        agregar(texto, 'pz-asist-yo');
        entrada.value = '';
        ocupado(true);
        var escribiendo = agregar(textoEscribiendo, 'pz-asist-bot pz-asist-escribiendo');

        obtenerCsrf()
            .then(function (token) {
                var cabeceras = { 'Content-Type': 'application/json', 'Accept': 'application/json' };
                cabeceras[token.cabecera] = token.token;
                return fetch(url, { method: 'POST', headers: cabeceras, credentials: 'same-origin', body: JSON.stringify({ mensaje: texto }) });
            })
            .then(function (respuesta) {
                return respuesta.json().catch(function () { return {}; }).then(function (datos) {
                    return { ok: respuesta.ok, datos: datos };
                });
            })
            .then(function (resultado) {
                escribiendo.remove();
                if (resultado.ok && resultado.datos.respuesta) {
                    agregar(resultado.datos.respuesta, 'pz-asist-bot');
                } else {
                    agregar(resultado.datos.error || textoError, 'pz-asist-bot pz-asist-error');
                }
            })
            .catch(function () {
                escribiendo.remove();
                agregar(textoError, 'pz-asist-bot pz-asist-error');
            })
            .finally(function () {
                ocupado(false);
                if (!panel.hidden && !entrada.disabled) { entrada.focus(); }
            });
    }

    function obtenerCsrf() {
        if (csrf) { return Promise.resolve(csrf); }
        return fetch(urlToken, { credentials: 'same-origin', headers: { 'Accept': 'application/json' } })
            .then(function (respuesta) {
                if (!respuesta.ok) { throw new Error('token'); }
                return respuesta.json();
            })
            .then(function (datos) { csrf = datos; return csrf; });
    }

    if (entrada.disabled) { entrada.setAttribute('data-bloqueado', 'true'); }

    boton.addEventListener('click', function () { abrir(panel.hidden); });
    cerrar.addEventListener('click', function () { abrir(false); });
    panel.addEventListener('keydown', function (evento) {
        if (evento.key === 'Escape') { abrir(false); }
    });
    // Enter envía porque el campo está dentro de un formulario
    formulario.addEventListener('submit', function (evento) {
        evento.preventDefault();
        mandar(entrada.value);
    });
    if (sugerencias) {
        sugerencias.querySelectorAll('.pz-asist-sugerencia').forEach(function (b) {
            b.addEventListener('click', function () { mandar(b.textContent); });
        });
    }
})();
