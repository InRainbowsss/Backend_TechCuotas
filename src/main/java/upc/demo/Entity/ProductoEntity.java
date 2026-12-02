package upc.demo.Entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Tabla producto. Producto o servicio de una tienda, con precio al contado y precio de crédito.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "producto", schema = "public")
public class ProductoEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_producto")
    private Integer idProducto;

    @Column(name = "id_tienda")
    private Integer idTienda;

    @Column(name = "codigo")
    private String codigo;

    @Column(name = "nombre")
    private String nombre;

    @Column(name = "proveedor")
    private String proveedor;

    @Column(name = "marca")
    private String marca;

    @Column(name = "descripcion")
    private String descripcion;

    @Column(name = "unidad_medida")
    private String unidadMedida = "UNIDAD";

    @Column(name = "imagen_url")
    private String imagenUrl;

    @Column(name = "precio_contado")
    private BigDecimal precioContado;

    @Column(name = "precio_credito")
    private BigDecimal precioCredito;

    @Column(name = "permite_fin_mes")
    private Boolean permiteFinMes = true;

    @Column(name = "permite_cuotas")
    private Boolean permiteCuotas = true;

    @Column(name = "estado")
    private Boolean estado = true;

    @Column(name = "fecha_registro", insertable = false, updatable = false)
    private LocalDateTime fechaRegistro;
}
