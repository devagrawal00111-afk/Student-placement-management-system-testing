package com.placement.logging;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.function.Function;
import java.util.logging.FileHandler;
import java.util.logging.Formatter;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

/**
 * Configures application diagnostics so secrets, personal data, and stack traces
 * are kept out of console output and redacted in log files.
 */
public final class LogConfig {

    private static final String ROOT_LOGGER_NAME = "com.placement";
    private static final String LOG_DIR_ENV = "SPMS_LOG_DIR";
    private static final String DEFAULT_LOG_DIR = "logs";
    private static final int MAX_LOG_BYTES = 1_048_576; // 1 MB
    private static final int LOG_FILE_COUNT = 3;

    private LogConfig() {
    }

    public static void configure(Function<String, String> env) {
        Logger appLogger = Logger.getLogger(ROOT_LOGGER_NAME);
        appLogger.setUseParentHandlers(false);
        appLogger.setLevel(Level.INFO);

        for (Handler existing : appLogger.getHandlers()) {
            appLogger.removeHandler(existing);
            existing.close();
        }

        String configuredDir = env.apply(LOG_DIR_ENV);
        String logDirName = (configuredDir == null || configuredDir.isBlank())
                ? DEFAULT_LOG_DIR
                : configuredDir.trim();

        try {
            Path logDir = Path.of(logDirName);
            Files.createDirectories(logDir);
            String pattern = logDir.resolve("spms-%g.log").toString();
            FileHandler fileHandler = new FileHandler(pattern, MAX_LOG_BYTES, LOG_FILE_COUNT, true);
            fileHandler.setLevel(Level.INFO);
            fileHandler.setFormatter(new SafeFormatter());
            appLogger.addHandler(fileHandler);
        } catch (IOException | RuntimeException ignored) {
            // Do not crash the application or expose local file paths if logging cannot be initialized.
        }
    }

    private static final class SafeFormatter extends Formatter {
        @Override
        public String format(LogRecord record) {
            String message = LogRedactor.redact(formatMessage(record));
            String thrownType = record.getThrown() != null
                    ? " exception=" + record.getThrown().getClass().getSimpleName()
                    : "";
            return Instant.ofEpochMilli(record.getMillis())
                    + " " + record.getLevel().getName()
                    + " " + record.getLoggerName()
                    + " - " + message
                    + thrownType
                    + System.lineSeparator();
        }
    }
}
