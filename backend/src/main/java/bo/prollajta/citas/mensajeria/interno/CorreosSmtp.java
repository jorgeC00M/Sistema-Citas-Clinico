package bo.prollajta.citas.mensajeria.interno;

import bo.prollajta.citas.mensajeria.Correos;
import jakarta.annotation.PreDestroy;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Component
class CorreosSmtp implements Correos {

    private static final Logger log = LoggerFactory.getLogger(CorreosSmtp.class);

    private final JavaMailSender smtp;
    private final String remitente;
    private final ExecutorService hilos = Executors.newVirtualThreadPerTaskExecutor();

    CorreosSmtp(JavaMailSender smtp, @Value("${app.correo-remitente}") String remitente) {
        this.smtp = smtp;
        this.remitente = remitente;
    }

    @Override
    public void enviar(Correo correo) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    hilos.execute(() -> enviarAhora(correo));
                }
            });
        } else {
            hilos.execute(() -> enviarAhora(correo));
        }
    }

    private void enviarAhora(Correo correo) {
        var mensaje = new SimpleMailMessage();
        mensaje.setFrom(remitente);
        mensaje.setTo(correo.para());
        mensaje.setSubject(correo.asunto());
        mensaje.setText(correo.texto());
        try {
            smtp.send(mensaje);
        } catch (MailException e) {
            // Sin el mensaje de la excepción: suele incluir la dirección del destinatario.
            log.error("No se pudo enviar el correo \"{}\": {}", correo.asunto(), e.getClass().getSimpleName());
        }
    }

    @PreDestroy
    void terminar() throws InterruptedException {
        hilos.shutdown();
        hilos.awaitTermination(20, TimeUnit.SECONDS);
    }
}
