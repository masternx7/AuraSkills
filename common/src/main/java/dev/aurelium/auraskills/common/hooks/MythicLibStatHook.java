package dev.aurelium.auraskills.common.hooks;

import dev.aurelium.auraskills.common.AuraSkillsPlugin;
import dev.aurelium.auraskills.common.user.User;
import org.spongepowered.configurate.ConfigurationNode;

public abstract class MythicLibStatHook extends Hook {

    protected MythicLibStatHook(AuraSkillsPlugin plugin, ConfigurationNode config) {
        super(plugin, config);
    }

    public abstract void refreshRewards(User user);

    public abstract void clearRewards();

    @Override
    public Class<? extends Hook> getTypeClass() {
        return MythicLibStatHook.class;
    }
}
