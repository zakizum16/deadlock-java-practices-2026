package ru.etu.deadlock.sync;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
class SyncJobs {
    static final Logger LOG = LoggerFactory.getLogger(SyncJobs.class);

    @Bean
    @ConditionalOnProperty(name = "deadlock.sync.once", havingValue = "true")
    ApplicationRunner singleImport(MatchImporter importer) {
        return args -> {
            var result = importer.run(); // Startup fails visibly if the provider or DB is unavailable.
            LOG.info("DEADLOCK_SYNC_RESULT inserted={} existing={} rejected={} busy={}",
                    result.inserted(), result.existing(), result.rejected(), result.busy());
        };
    }

    @Component
    @ConditionalOnProperty(name = "deadlock.sync.enabled", havingValue = "true")
    static class Timer {
        private final MatchImporter importer;
        private final boolean once;

        Timer(MatchImporter importer, @Value("${deadlock.sync.once:false}") boolean once) {
            this.importer = importer;
            this.once = once;
        }

        @Scheduled(initialDelayString = "${deadlock.sync.initial-delay-ms:15000}",
                fixedDelayString = "${deadlock.sync.delay-ms:600000}")
        void tick() {
            if (once) return;
            try {
                var r = importer.run();
                LOG.info("DEADLOCK_SYNC_RESULT inserted={} existing={} rejected={} busy={}",
                        r.inserted(), r.existing(), r.rejected(), r.busy());
            } catch (Exception e) {
                LOG.warn("Deadlock import paused; next scheduled pass will retry: {}", e.getMessage());
            }
        }
    }
}
