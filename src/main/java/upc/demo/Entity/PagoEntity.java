package upc.demo.Entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Tabla pago. Pago total de un estado de cuenta (no se admiten pagos parciales).
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "pago", schema = "public")
public class PagoEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_pago")
    private Integer idPago;

    @Column(name = "id_cliente")
    private Integer idCliente;

    @Column(name = "id_tienda")
    private Integer idTienda;

    @Column(name = "fecha_pago_real")
    private LocalDateTime fechaPagoReal;

    @Column(name = "monto_pagado")
    private BigDecimal montoPagado;

    @Column(name = "medio_pago")
    private String medioPago = "EFECTIVO";

    @Column(name = "comprobante")
    private String comprobante;

    @Column(name = "fecha_registro", insertable = false, updatable = false)
    private LocalDateTime fechaRegistro;

    @Column(name = "id_estado_cuenta")
    private Integer idEstadoCuenta;
}
