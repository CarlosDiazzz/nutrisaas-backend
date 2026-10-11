package mx.nutrisaas.auth.dto;

/**
 * Lo que devuelve el servicio de autenticación: la respuesta para el cuerpo y el token de
 * renovación en claro, que el controlador coloca en la cookie (el servicio no conoce HTTP).
 */
public record ResultadoSesion(SesionResponse sesion, String tokenRenovacion) {}
