package com.puntoypapel.inventario;

public record RestablecerContrasenaRequest(String password) {
    public void validar() {
        ValidacionContrasena.validar(password);
    }
}
