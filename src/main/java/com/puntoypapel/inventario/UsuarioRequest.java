package com.puntoypapel.inventario;

public record UsuarioRequest(String nombreUsuario, String password, Rol rol) {
    public void validar() {
        if (nombreUsuario == null || nombreUsuario.isBlank()) {
            throw new IllegalArgumentException("El nombre de usuario es obligatorio.");
        }
        if (nombreUsuario.contains(":")) {
            throw new IllegalArgumentException("El nombre de usuario no puede incluir dos puntos.");
        }
        ValidacionContrasena.validar(password);
        if (rol == null) {
            throw new IllegalArgumentException("El rol es obligatorio.");
        }
    }
}
