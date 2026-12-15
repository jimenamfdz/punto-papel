package com.puntoypapel.inventario;

final class ValidacionContrasena {
    private ValidacionContrasena() { }

    static void validar(String password) {
        if (password == null || password.isBlank() || password.length() < 8) {
            throw new IllegalArgumentException("La contraseña debe tener al menos 8 caracteres.");
        }
        if (password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("La contraseña supera el límite de 72 bytes.");
        }
    }
}
