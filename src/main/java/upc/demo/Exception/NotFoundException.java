package upc.demo.Exception;

/**
 * El registro solicitado no existe. Se responde con HTTP 404.
 */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String mensaje) {
        super(mensaje);
    }
}
