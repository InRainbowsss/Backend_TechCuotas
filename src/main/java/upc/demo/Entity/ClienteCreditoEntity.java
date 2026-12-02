package upc.demo.Entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * Tabla cliente_credito. Cliente de una tienda y sus condiciones de crédito (tasas, límite, corte y pago).
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "cliente_credito", schema = "public")
public class ClienteCreditoEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_cliente")
    private Integer idCliente;

    @Column(name = "id_tienda")
    private Integer idTienda;

    @Column(name = "id_usuario")
    private Integer idUsuario;

    @Column(name = "dni")
    private String dni;

    @Column(name = "nombres")
    private String nombres;

    @Column(name = "apellidos")
    private String apellidos;

    @Column(name = "telefono")
    private String telefono;

    @Column(name = "direccion")
    private String direccion;

    @Column(name = "moneda")
    private String moneda = "PEN";

    @Column(name = "limite_credito")
    private BigDecimal limiteCredito;

    @Column(name = "tipo_tasa")
    private String tipoTasa = "EFECTIVA";

    @Column(name = "tasa_interes")
    private BigDecimal tasaInteres;

    @Column(name = "periodo_tasa")
    private String periodoTasa = "ANUAL";

    @Column(name = "capitalizacion_tasa")
    private String capitalizacionTasa;

    @Column(name = "tipo_tasa_mora")
    private String tipoTasaMora = "EFECTIVA";

    @Column(name = "tasa_mora")
    private BigDecimal tasaMora = BigDecimal.ZERO;

    @Column(name = "periodo_tasa_mora")
    private String periodoTasaMora = "ANUAL";

    @Column(name = "capitalizacion_mora")
    private String capitalizacionMora;

    @Column(name = "dia_corte")
    private Integer diaCorte;

    @Column(name = "hora_corte")
    private LocalTime horaCorte = LocalTime.of(23, 59, 59);

    @Column(name = "dia_pago")
    private Integer diaPago;

    @Column(name = "plazo_maximo_meses")
    private Integer plazoMaximoMeses;

    @Column(name = "estado")
    private Boolean estado = true;

    @Column(name = "fecha_registro", insertable = false, updatable = false)
    private LocalDateTime fechaRegistro;
}
