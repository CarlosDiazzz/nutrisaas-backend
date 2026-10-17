package mx.nutrisaas.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Habilita las tareas programadas (@Scheduled). */
@Configuration
@EnableScheduling
public class ProgramacionConfig {}
