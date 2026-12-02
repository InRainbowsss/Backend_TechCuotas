package upc.demo.Entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Tabla detalle_compra. Línea de una compra: producto, cantidad, precio de crédito y subtotal.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "detalle_compra", schema = "public")
public class DetalleCompraEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_detalle")
    private Integer idDetalle;

    @Column(name = "id_compra")
    private Integer idCompra;

    @Column(name = "id_tienda")
    private Integer idTienda;

    @Column(name = "id_producto")
    private Integer idProducto;

    @Column(name = "cantidad")
    private BigDecimal cantidad;

    @Column(name = "precio_unitario")
    private BigDecimal precioUnitario;

    @Column(name = "subtotal")
    private BigDecimal subtotal;
}
