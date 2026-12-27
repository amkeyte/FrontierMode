package com.arryn.frontiermode;

import com.arryn.frontiermode.keeper.KeeperAPI;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.config.Configuration;
import org.apache.logging.log4j.core.config.LoggerConfig;
import org.apache.logging.log4j.core.filter.AbstractFilter;

/**
 * Drops vanilla's INFO line for the death of a boss.
 *
 * <p>{@code LivingEntity.die()} logs {@code "Named entity {} died: {}"} for every entity with a custom name, and a boss
 * always has one. The line comes from vanilla's own logger, so a log4j filter goes on that logger. It is installed from
 * code and not from a config file, so it holds on any server and any dev run.
 *
 * <p>Only a line that names a boss is dropped. A tamed pet or a mob a player renamed still logs its death, unless the
 * player gave it a boss's name.
 */
final class LogFilters {

    private static final String LIVING_ENTITY_LOGGER = "net.minecraft.world.entity.LivingEntity";

    private LogFilters() {
    }

    static void install() {
        LoggerContext ctx = (LoggerContext) LogManager.getContext(false);
        Configuration config = ctx.getConfiguration();

        // A LoggerConfig for this logger name alone. It is additive, so it still writes to the parents' appenders, and
        // the filter touches nothing else.
        LoggerConfig loggerConfig = new LoggerConfig(LIVING_ENTITY_LOGGER, Level.INFO, true);
        loggerConfig.addFilter(new OwnNamedMobDeathFilter());
        config.addLogger(LIVING_ENTITY_LOGGER, loggerConfig);
        ctx.updateLoggers();
    }

    private static final class OwnNamedMobDeathFilter extends AbstractFilter {

        OwnNamedMobDeathFilter() {
            super(Result.DENY, Result.NEUTRAL);
        }

        @Override
        public Result filter(LogEvent event) {
            String message = event.getMessage().getFormattedMessage();
            if (message.startsWith("Named entity ") && message.contains("'" + KeeperAPI.BOSS_NAME + "'")) {
                return onMatch;
            }
            return onMismatch;
        }
    }
}
