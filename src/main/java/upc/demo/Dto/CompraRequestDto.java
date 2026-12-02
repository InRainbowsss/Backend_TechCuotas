package upc.demo.Dto;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Datos para registrar (o previsualizar) una compra al crédito.
 */
@Data
@NoArgsConstructor
public class CompraRequestDto {

    private Integer idTienda;
    private Integer idCliente;
    private LocalDateTime fechaCompra;
    private String modalidadPago;
    private Integer numeroCuotas;
    private List<ItemCompraDto> items = new ArrayList<>();
}
