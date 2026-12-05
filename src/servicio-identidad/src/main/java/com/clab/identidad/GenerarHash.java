package com.clab.identidad;

import java.util.Arrays;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/** Lee la contraseña sin eco; nunca la recibe como argumento de proceso. */
public class GenerarHash {
    public static void main(String[] args) {
        var console = System.console();
        if (console == null) throw new IllegalStateException("Ejecutar desde una terminal interactiva");
        char[] value = console.readPassword("Contraseña local de prueba: ");
        if (value == null || value.length < 12) throw new IllegalArgumentException("Usar al menos 12 caracteres");
        try { System.out.println(new BCryptPasswordEncoder().encode(new String(value))); }
        finally { Arrays.fill(value, '\0'); }
    }
}
