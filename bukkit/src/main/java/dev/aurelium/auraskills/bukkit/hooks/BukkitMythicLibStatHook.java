package dev.aurelium.auraskills.bukkit.hooks;

import dev.aurelium.auraskills.api.skill.Skill;
import dev.aurelium.auraskills.bukkit.AuraSkills;
import dev.aurelium.auraskills.bukkit.user.BukkitUser;
import dev.aurelium.auraskills.common.hooks.MythicLibStatHook;
import dev.aurelium.auraskills.common.reward.SkillReward;
import dev.aurelium.auraskills.common.reward.type.MythicLibStatReward;
import dev.aurelium.auraskills.common.user.User;
import io.lumine.mythic.lib.api.event.session.SessionUpdateEvent;
import io.lumine.mythic.lib.api.player.MMOPlayerData;
import io.lumine.mythic.lib.api.stat.StatMap;
import io.lumine.mythic.lib.api.stat.modifier.StatModifier;
import io.lumine.mythic.lib.manager.StatManager;
import io.lumine.mythic.lib.player.modifier.ModifierType;
import io.lumine.mythic.lib.profile.ProfileSessionState;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.configurate.BasicConfigurationNode;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class BukkitMythicLibStatHook extends MythicLibStatHook implements Listener {

    private static final String MODIFIER_KEY = "AuraSkills:skill_rewards";
    private final AuraSkills plugin;

    private BukkitMythicLibStatHook(AuraSkills plugin) {
        super(plugin, BasicConfigurationNode.root());
        this.plugin = plugin;
    }

    public static void register(AuraSkills plugin) {
        var hook = new BukkitMythicLibStatHook(plugin);
        plugin.getServer().getPluginManager().registerEvents(hook, plugin);
        plugin.getHookManager().registerHook(MythicLibStatHook.class, hook);
    }

    @Override
    public String formatStat(String stat, double value) {
        return StatManager.format(stat, value);
    }

    @Override
    public @Nullable StatDetails getStatDetails(User user, String stat) {
        Player player = ((BukkitUser) user).getPlayer();
        MMOPlayerData data = player == null ? null : MMOPlayerData.online(player);
        if (data == null || !data.isPlaying()) return null;

        var instance = data.getStatMap().getInstance(stat);
        var modifiers = instance.getModifiers().stream()
                .sorted(Comparator.comparing(StatModifier::getKey).thenComparingDouble(StatModifier::getValue))
                .map(modifier -> {
                    ModifierType type = modifier.getType();
                    String value = type == ModifierType.FLAT ? instance.format(modifier.getValue())
                            : StatManager.format("", modifier.getValue()) + type.toStringSuffix();
                    return new StatDetails.Modifier(modifier.getKey(), value);
                })
                .toList();
        return new StatDetails(instance.formatFinal(), instance.format(instance.getBase()), modifiers);
    }

    @Override
    public void refreshRewards(User user) {
        Player player = ((BukkitUser) user).getPlayer();
        if (player != null) {
            refreshRewards(player);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onSessionUpdate(SessionUpdateEvent event) {
        if (event.getNewState() == ProfileSessionState.OPEN && event.getPlayerData().isOnline()) {
            refreshRewards(event.getPlayerData().getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorldChange(PlayerChangedWorldEvent event) {
        applyRewards(event.getPlayer());
    }

    private void refreshRewards(Player player) {
        plugin.getScheduler().executeAtEntity(player, task -> applyRewards(player));
    }

    private void applyRewards(Player player) {
        User user = plugin.getUserManager().getUser(player.getUniqueId());
        MMOPlayerData data = MMOPlayerData.online(player);
        if (user == null || data == null || !data.isPlaying()) return;

        Map<StatBonus, Double> totals = plugin.getWorldManager().isInDisabledWorld(player.getLocation())
                ? Map.of() : getRewardTotals(user);
        StatMap statMap = data.getStatMap();
        statMap.bufferUpdates(() -> {
            removeModifiers(statMap);
            for (var entry : totals.entrySet()) {
                if (entry.getValue() == 0.0) continue;
                StatBonus bonus = entry.getKey();
                new StatModifier(MODIFIER_KEY, bonus.stat(), entry.getValue(), bonus.type()).register(data);
            }
        });
    }

    private Map<StatBonus, Double> getRewardTotals(User user) {
        Map<StatBonus, Double> totals = new HashMap<>();
        int startLevel = plugin.config().getStartLevel();
        for (Skill skill : plugin.getSkillManager().getSkillValues()) {
            if (!skill.isEnabled()) continue;

            int level = user.getSkillLevel(skill);
            for (Map.Entry<Integer, List<SkillReward>> entry : plugin.getRewardManager().getRewardTable(skill).getRewardsMap().entrySet()) {
                if (entry.getKey() <= startLevel || entry.getKey() > level) continue;
                for (SkillReward reward : entry.getValue()) {
                    if (reward instanceof MythicLibStatReward statReward) {
                        ModifierType type = statReward.isRelative() ? ModifierType.RELATIVE : ModifierType.FLAT;
                        totals.merge(new StatBonus(statReward.getStat(), type), statReward.getValue(), Double::sum);
                    }
                }
            }
        }
        return totals;
    }

    @Override
    public void clearRewards() {
        if (!plugin.getServer().getPluginManager().isPluginEnabled("MythicLib")) return;

        for (Player player : Bukkit.getOnlinePlayers()) {
            MMOPlayerData data = MMOPlayerData.online(player);
            if (data == null) continue;
            StatMap statMap = data.getStatMap();
            statMap.bufferUpdates(() -> removeModifiers(statMap));
        }
    }

    private void removeModifiers(StatMap statMap) {
        statMap.getInstances().forEach(instance -> instance.removeIf(MODIFIER_KEY::equals));
    }

    private record StatBonus(String stat, ModifierType type) {
    }
}
