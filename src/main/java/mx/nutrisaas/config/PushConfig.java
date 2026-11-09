package mx.nutrisaas.config;

import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;
import mx.nutrisaas.notificaciones.push.PushProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/** Configuración tipada del push y el ejecutor propio donde se envían, fuera de la petición del usuario. */
@Configuration
@EnableAsync
@EnableConfigurationProperties(PushProperties.class)
public class PushConfig {

    public static final String EJECUTOR_PUSH = "pushExecutor";

    private static final int HILOS_BASE = 2;
    private static final int HILOS_MAXIMOS = 4;
    private static final int COLA = 200;
    private static final int SEGUNDOS_DE_ESPERA_AL_APAGAR = 10;

    @Bean(name = EJECUTOR_PUSH)
    Executor ejecutorPush() {
        ThreadPoolTaskExecutor ejecutor = new ThreadPoolTaskExecutor();
        ejecutor.setCorePoolSize(HILOS_BASE);
        ejecutor.setMaxPoolSize(HILOS_MAXIMOS);
        ejecutor.setQueueCapacity(COLA);
        ejecutor.setThreadNamePrefix("push-");
        // Con la cola llena se envía en el hilo que publicó el evento, en lugar de perder el push.
        ejecutor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        ejecutor.setWaitForTasksToCompleteOnShutdown(true);
        ejecutor.setAwaitTerminationSeconds(SEGUNDOS_DE_ESPERA_AL_APAGAR);
        return ejecutor;
    }
}
