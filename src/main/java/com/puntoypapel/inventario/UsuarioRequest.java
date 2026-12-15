package com.puntoypapel.inventario;

public record UsuarioRequest(String nombreUsuario, String password, Rol rol) {
    public void validar() {
        if (nombreUsuario == null || nombreUsuario.isBlank()) {
            throw new IllegalArgumentException("El nombre de usuario es obligatorio.");
        }
        if (nombreUsuario.contains(":")) {
            throw new IllegalArgumentException("El nombre de usuario no puede incluir dos puntos.");
        }
        if (password == null || password.isBlank() || password.length() < 8) {
            throw new IllegalArgumentException("La contraseña debe tener al menos 8 caracteres.");
        }
        if (password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("La contraseña supera el límite de 72 bytes.");
        }
        if (rol == null) {
            throw new IllegalArgumentException("El rol es obligatorio.");
        }
    }
}
