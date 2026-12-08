package PrivateZone.PrivateZone.service;

import java.util.List;
import tools.jackson.databind.JsonNode;

public interface ModeloIaClient {

    // true si el modelo tiene la llave configurada
    boolean estaConfigurado();

    // manda la conversación y las herramientas y devuelve el turno del modelo tal como llegó (con todos sus campos); lanza AsistenteException si falla
    JsonNode generar(String instrucciones, List<JsonNode> contenidos, JsonNode herramientas);
}
