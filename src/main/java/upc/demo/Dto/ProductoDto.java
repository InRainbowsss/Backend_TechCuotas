package upc.demo.Dto;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Producto o servicio (pantalla Productos y servicios).
 */
@Data
@NoArgsConstructor
public class ProductoDto {

    private Integer idProducto;
    private Integer idTienda;
    private String codigo;
    private String nombre;
    private String proveedor;
    private String marca;
    private String descripcion;
    private String unidadMedida;
    private String imagenUrl;
    private BigDecimal precioContado;
    private BigDecimal precioCredito;
    private Boolean permiteFinMes;
    private Boolean permiteCuotas;
    private Boolean estado;
    private LocalDateTime fechaRegistro;
}
