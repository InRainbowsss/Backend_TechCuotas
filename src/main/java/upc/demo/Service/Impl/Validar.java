package upc.demo.Service.Impl;

import upc.demo.Exception.BusinessException;

import java.math.BigDecimal;
import java.util.Set;

/**
 * Validaciones comunes de los formularios (mensajes claros para el usuario).
 */
final class Validar {

    static final Set<String> PERIODOS = Set.of("ANUAL", "SEMESTRAL", "TRIMESTRAL", "BIMESTRAL", "MENSUAL", "QUINCENAL", "DIARIA");
    static final Set<String> TIPOS_TASA = Set.of("NOMINAL", "EFECTIVA");
    static final Set<String> MONEDAS = Set.of("PEN", "USD");
    static final Set<String> MEDIOS_PAGO = Set.of("EFECTIVO", "YAPE", "PLIN", "TRANSFERENCIA", "TARJETA");

    private Validar() {
    }

    static String texto(String valor, String campo, int maximo) {
        if (valor == null || valor.isBlank()) {
            throw new BusinessException("El campo " + campo + " es obligatorio.");
        }
        String limpio = valor.trim();
        if (limpio.length() > maximo) {
            throw new BusinessException("El campo " + campo + " admite como máximo " + maximo + " caracteres.");
        }
        return limpio;
    }

    static String opcional(String valor, String campo, int maximo) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        return texto(valor, campo, maximo);
    }

    static <T> T requerido(T valor, String campo) {
        if (valor == null) {
            throw new BusinessException("El campo " + campo + " es obligatorio.");
        }
        return valor;
    }

    static BigDecimal positivo(BigDecimal valor, String campo) {
        requerido(valor, campo);
        if (valor.signum() <= 0) {
            throw new BusinessException("El campo " + campo + " debe ser mayor que cero.");
        }
        return valor;
    }

    static String digitos(String valor, String campo, int cantidad) {
        String limpio = texto(valor, campo, cantidad);
        if (!limpio.matches("\\d{" + cantidad + "}")) {
            throw new BusinessException("El campo " + campo + " debe tener exactamente " + cantidad + " dígitos.");
        }
        return limpio;
    }

    static String catalogo(String valor, String campo, Set<String> permitidos) {
        String v = texto(valor, campo, 20).toUpperCase();
        if (!permitidos.contains(v)) {
            throw new BusinessException("Valor no válido para " + campo + ": " + valor + ". Permitidos: " + permitidos);
        }
        return v;
    }

    static int rango(Integer valor, String campo, int minimo, int maximo) {
        requerido(valor, campo);
        if (valor < minimo || valor > maximo) {
            throw new BusinessException("El campo " + campo + " debe estar entre " + minimo + " y " + maximo + ".");
        }
        return valor;
    }

    static String email(String valor) {
        String e = texto(valor, "email", 100);
        if (!e.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            throw new BusinessException("El email no tiene un formato válido.");
        }
        return e.toLowerCase();
    }
}
