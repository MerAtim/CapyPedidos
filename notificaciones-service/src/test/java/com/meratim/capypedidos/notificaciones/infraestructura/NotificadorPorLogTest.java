package com.meratim.capypedidos.notificaciones.infraestructura;

import static org.assertj.core.api.Assertions.assertThat;

import com.meratim.capypedidos.notificaciones.aplicacion.Notificacion;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class NotificadorPorLogTest {

    @Test
    void escribeElMailSimuladoEnElLog(CapturedOutput salida) {
        var pedido = UUID.randomUUID();

        new NotificadorPorLog().enviar(new Notificacion(pedido, "Tu pedido está confirmado", "Total: $100,00."));

        assertThat(salida).contains("[mail simulado]", pedido.toString(), "Tu pedido está confirmado");
    }
}
