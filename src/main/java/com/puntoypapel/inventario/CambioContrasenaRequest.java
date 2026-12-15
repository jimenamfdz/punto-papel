package com.puntoypapel.inventario;

public record CambioContrasenaRequest(String actualPassword, String nuevaPassword) {
    public void validar() {
        if (actualPassword == null || actualPassword.isBlank()) {
            throw new IllegalArgumentException("La contraseña actual es obligatoria.");
        }
        ValidacionContrasena.validar(nuevaPassword);
        if (actualPassword.equals(nuevaPassword)) {
            throw new IllegalArgumentException("La nueva contraseña debe ser diferente.");
        }
    }
}
