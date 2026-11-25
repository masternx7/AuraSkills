package dev.aurelium.auraskills.common.reward.type;

import dev.aurelium.auraskills.api.skill.Skill;
import dev.aurelium.auraskills.common.AuraSkillsPlugin;
import dev.aurelium.auraskills.common.hooks.MythicLibStatHook;
import dev.aurelium.auraskills.common.message.type.LevelerFormat;
import dev.aurelium.auraskills.common.reward.SkillReward;
import dev.aurelium.auraskills.common.user.User;
import dev.aurelium.auraskills.common.util.text.TextUtil;
import org.jetbrains.annotations.Nullable;

import java.text.DecimalFormat;
import java.util.Locale;

public class MythicLibStatReward extends SkillReward {

    private final String stat;
    private final double value;
    private final boolean relative;
    private final String name;
    private final String color;
    private final String displayValue;

    public MythicLibStatReward(AuraSkillsPlugin plugin, Skill skill, String stat, double value,
                               boolean relative, String name, String color, @Nullable String format) {
        super(plugin, skill);
        this.stat = stat;
        this.value = value;
        this.relative = relative;
        this.name = name;
        this.color = color;
        if (format == null && !relative) {
            this.displayValue = hooks.getHook(MythicLibStatHook.class).formatStat(stat, value);
        } else {
            this.displayValue = new DecimalFormat(format != null ? format : "0.####").format(value) + (relative ? "%" : "");
        }
    }

    @Override
    public void giveReward(User user, Skill skill, int level) {
        if (hooks.isRegistered(MythicLibStatHook.class)) {
            hooks.getHook(MythicLibStatHook.class).refreshRewards(user);
        }
    }

    public String getStat() {
        return stat;
    }

    public double getValue() {
        return value;
    }

    public boolean isRelative() {
        return relative;
    }

    public String getDisplayName() {
        return name;
    }

    public String getColor() {
        return color;
    }

    @Override
    public String getMenuMessage(User user, Locale locale, Skill skill, int level) {
        return formatMessage(plugin.getMenuHelper().getFormat("level_progression", "stat_reward_entry"));
    }

    @Override
    public String getChatMessage(User user, Locale locale, Skill skill, int level) {
        return formatMessage(plugin.getMessageProvider().getRaw(LevelerFormat.STAT_LEVEL, locale));
    }

    private String formatMessage(String template) {
        return TextUtil.replace(template, "{color}", color, "{num}", displayValue, "{symbol}", "", "{stat}", name);
    }
}
