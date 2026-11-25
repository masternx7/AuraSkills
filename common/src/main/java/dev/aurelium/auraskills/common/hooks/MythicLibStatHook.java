package dev.aurelium.auraskills.common.hooks;

import dev.aurelium.auraskills.common.AuraSkillsPlugin;
import dev.aurelium.auraskills.common.user.User;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.configurate.ConfigurationNode;

import java.util.List;

public abstract class MythicLibStatHook extends Hook {

    protected MythicLibStatHook(AuraSkillsPlugin plugin, ConfigurationNode config) {
        super(plugin, config);
    }

    public abstract void refreshRewards(User user);

    public abstract void clearRewards();

    public abstract String formatStat(String stat, double value);

    public abstract @Nullable StatDetails getStatDetails(User user, String stat);

    @Override
    public Class<? extends Hook> getTypeClass() {
        return MythicLibStatHook.class;
    }

    public record StatDetails(String current, String base, List<Modifier> modifiers) {
        public record Modifier(String source, String value) {}
    }
}
