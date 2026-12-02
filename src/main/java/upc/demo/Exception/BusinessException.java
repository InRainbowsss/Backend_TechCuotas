package upc.demo.Exception;

/**
 * Error de regla de negocio (crédito insuficiente, pago parcial, etc.).
 * Se responde al frontend con HTTP 400 y el mensaje en español.
 */
public class BusinessException extends RuntimeException {

    public BusinessException(String mensaje) {
        super(mensaje);
    }
}
