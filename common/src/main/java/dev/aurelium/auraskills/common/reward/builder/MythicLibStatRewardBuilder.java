package dev.aurelium.auraskills.common.reward.builder;

import dev.aurelium.auraskills.common.AuraSkillsPlugin;
import dev.aurelium.auraskills.common.reward.SkillReward;
import dev.aurelium.auraskills.common.reward.type.MythicLibStatReward;
import org.jetbrains.annotations.Nullable;

public class MythicLibStatRewardBuilder extends RewardBuilder {

    private String stat;
    private double value;
    private boolean relative;
    private String name;
    private String color;
    private @Nullable String format;

    public MythicLibStatRewardBuilder(AuraSkillsPlugin plugin) {
        super(plugin);
    }

    public MythicLibStatRewardBuilder stat(String stat, double value, boolean relative) {
        this.stat = stat;
        this.value = value;
        this.relative = relative;
        return this;
    }

    public MythicLibStatRewardBuilder display(String name, String color, @Nullable String format) {
        this.name = name;
        this.color = color;
        this.format = format;
        return this;
    }

    @Override
    public SkillReward build() {
        return new MythicLibStatReward(plugin, skill, stat, value, relative, name, color, format);
    }
}
