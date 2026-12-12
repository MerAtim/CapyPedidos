package com.meratim.capypedidos.notificaciones.aplicacion;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Arma el aviso que corresponde a cada final del pedido. */
@Service
public class AvisoDePedidosService {

    private static final Locale ARGENTINA = Locale.forLanguageTag("es-AR");

    private final Notificador notificador;

    public AvisoDePedidosService(Notificador notificador) {
        this.notificador = notificador;
    }

    public void pedidoConfirmado(UUID pedidoId, BigDecimal total) {
        notificador.enviar(new Notificacion(pedidoId, "Tu pedido está confirmado",
                "Reservamos todo lo que pediste. Total: $" + pesos(total) + "."));
    }

    public void pedidoRechazado(UUID pedidoId, String motivo) {
        notificador.enviar(new Notificacion(pedidoId, "No pudimos confirmar tu pedido",
                "Motivo: " + motivo + ". No se te cobró nada."));
    }

    public void pedidoCancelado(UUID pedidoId) {
        notificador.enviar(new Notificacion(pedidoId, "Cancelaste tu pedido",
                "El pedido quedó cancelado y no se te va a cobrar."));
    }

    /** {@code 9001.5} se escribe {@code 9.001,50}, como se lee en Argentina. */
    private static String pesos(BigDecimal monto) {
        return new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(ARGENTINA)).format(monto);
    }
}
