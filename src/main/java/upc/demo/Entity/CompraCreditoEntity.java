package upc.demo.Entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Tabla compra_credito. Venta al crédito. Guarda una copia de las tasas vigentes del cliente al momento de la compra.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "compra_credito", schema = "public")
public class CompraCreditoEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_compra")
    private Integer idCompra;

    @Column(name = "id_cliente")
    private Integer idCliente;

    @Column(name = "id_tienda")
    private Integer idTienda;

    @Column(name = "fecha_compra")
    private LocalDateTime fechaCompra;

    @Column(name = "modalidad_pago")
    private String modalidadPago;

    @Column(name = "numero_cuotas")
    private Integer numeroCuotas;

    @Column(name = "monto_total")
    private BigDecimal montoTotal;

    @Column(name = "fecha_corte_aplicable")
    private LocalDate fechaCorteAplicable;

    @Column(name = "fecha_pago_correspondiente")
    private LocalDate fechaPagoCorrespondiente;

    @Column(name = "dias_gracia")
    private Integer diasGracia;

    @Column(name = "capital_capitalizado")
    private BigDecimal capitalCapitalizado;

    @Column(name = "moneda_aplicada")
    private String monedaAplicada;

    @Column(name = "tipo_tasa_aplicada")
    private String tipoTasaAplicada;

    @Column(name = "tasa_aplicada")
    private BigDecimal tasaAplicada;

    @Column(name = "periodo_tasa_aplicada")
    private String periodoTasaAplicada;

    @Column(name = "capitalizacion_tasa_aplicada")
    private String capitalizacionTasaAplicada;

    @Column(name = "tipo_tasa_mora_aplicada")
    private String tipoTasaMoraAplicada;

    @Column(name = "tasa_mora_aplicada")
    private BigDecimal tasaMoraAplicada;

    @Column(name = "periodo_tasa_mora_aplicada")
    private String periodoTasaMoraAplicada;

    @Column(name = "capitalizacion_mora_aplicada")
    private String capitalizacionMoraAplicada;

    @Column(name = "estado")
    private String estado = "VIGENTE";

    @Column(name = "fecha_registro", insertable = false, updatable = false)
    private LocalDateTime fechaRegistro;
}
