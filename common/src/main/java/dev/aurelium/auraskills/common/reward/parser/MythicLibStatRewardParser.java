package dev.aurelium.auraskills.common.reward.parser;

import dev.aurelium.auraskills.api.skill.Skill;
import dev.aurelium.auraskills.common.AuraSkillsPlugin;
import dev.aurelium.auraskills.common.hooks.MythicLibStatHook;
import dev.aurelium.auraskills.common.reward.SkillReward;
import dev.aurelium.auraskills.common.reward.builder.MythicLibStatRewardBuilder;
import org.spongepowered.configurate.ConfigurationNode;

import java.util.Locale;

public class MythicLibStatRewardParser extends RewardParser {

    public MythicLibStatRewardParser(AuraSkillsPlugin plugin, Skill skill) {
        super(plugin, skill);
    }

    @Override
    public SkillReward parse(ConfigurationNode config) {
        if (!config.node("enabled").getBoolean(true)) return null;
        if (!plugin.getHookManager().isRegistered(MythicLibStatHook.class)) {
            throw new IllegalArgumentException("MythicLib must be enabled to use mythiclib_stat rewards");
        }

        String stat = config.node("stat").getString("").trim().toUpperCase(Locale.ROOT);
        if (!stat.matches("[A-Z][A-Z0-9_]*")) {
            throw new IllegalArgumentException("Invalid MythicLib stat ID: " + stat);
        }
        double value = config.node("value").getDouble(Double.NaN);
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException("MythicLib stat reward requires a finite numeric value");
        }

        return new MythicLibStatRewardBuilder(plugin)
                .stat(stat, value, config.node("relative").getBoolean(false))
                .display(config.node("name").getString(stat.replace('_', ' ')),
                        config.node("color").getString("&a"), config.node("format").getString("0.####"))
                .skill(skill)
                .build();
    }
}
