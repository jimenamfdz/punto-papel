package com.puntoypapel.inventario;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AdministradorInicial {
    @Bean
    ApplicationRunner crearAdministrador(UsuarioRepository usuarios, UsuarioService servicio,
            @Value("${ADMIN_INICIAL_USUARIO:}") String nombre,
            @Value("${ADMIN_INICIAL_PASSWORD:}") String password) {
        return args -> {
            if (usuarios.existsByRolAndActivoTrue(Rol.ADMIN)) {
                return;
            }
            if (nombre.isEmpty() && password.isEmpty()) {
                System.getLogger(AdministradorInicial.class.getName()).log(System.Logger.Level.WARNING,
                        "Sin administrador activo. Configura ADMIN_INICIAL_USUARIO y ADMIN_INICIAL_PASSWORD.");
                return;
            }
            servicio.registrar(new UsuarioRequest(nombre, password, Rol.ADMIN));
        };
    }
}
