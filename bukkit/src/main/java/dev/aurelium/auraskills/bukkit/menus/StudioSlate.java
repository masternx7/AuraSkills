package dev.aurelium.auraskills.bukkit.menus;

import dev.aurelium.auraskills.bukkit.AuraSkills;
import dev.aurelium.auraskills.bukkit.menus.shared.SkillLevelItem;
import dev.aurelium.slate.Slate;
import dev.aurelium.slate.menu.LoadedMenu;
import dev.aurelium.slate.option.SlateOptions;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;

public final class StudioSlate extends Slate {
    static final int REWARDS_PER_PAGE = 20;
    private final AuraSkillsDialog studio;

    public StudioSlate(AuraSkills plugin, SlateOptions options) {
        super(plugin, options);
        studio = new AuraSkillsDialog(this, plugin);
    }

    @Override
    public void addLoadedMenu(LoadedMenu menu) {
        if (menu.name().equals("level_progression")) menu = progressionMenu(menu);
        super.addLoadedMenu(menu);
    }

    private static LoadedMenu progressionMenu(LoadedMenu menu) {
        var slots = new LinkedHashSet<Integer>();
        Object track = menu.options().getOrDefault("track", SkillLevelItem.getDefaultTrack());
        if (track instanceof List<?> positions) {
            for (Object position : positions) {
                if (position instanceof Number slot && slot.intValue() >= 0 && slot.intValue() < menu.size() * 9) {
                    slots.add(slot.intValue());
                }
            }
        }
        // Keep the configured route first. Use interior slots when the old route was shorter.
        for (int slot = 9; slots.size() < REWARDS_PER_PAGE && slot < (menu.size() - 1) * 9; slot++) {
            slots.add(slot);
        }
        if (slots.size() < REWARDS_PER_PAGE) return menu;

        var options = new HashMap<>(menu.options());
        options.put("items_per_page", REWARDS_PER_PAGE);
        options.put("track", slots.stream().limit(REWARDS_PER_PAGE).toList());
        return new LoadedMenu(menu.name(), menu.title(), menu.size(), menu.items(), menu.components(),
                menu.formats(), menu.fillData(), options, menu.actions());
    }

    @Override
    public void openMenu(Player player, String name) {
        openMenu(player, name, Map.of(), 0);
    }

    @Override
    public void openMenu(Player player, String name, int page) {
        openMenu(player, name, Map.of(), page);
    }

    @Override
    public void openMenu(Player player, String name, Map<String, Object> properties) {
        openMenu(player, name, properties, 0);
    }

    @Override
    public void openMenu(Player player, String name, Map<String, Object> properties, int page) {
        getScheduler().run(player, () -> {
            try {
                openMenuUnchecked(player, name, properties, page);
            } catch (Exception failure) {
                closeMenu(player);
                getPlugin().getLogger().log(Level.WARNING, "Error opening Slate menu " + name, failure);
            }
        });
    }

    @Override
    public void openMenuUnchecked(Player player, String name, Map<String, Object> properties, int page) {
        if (!player.isOnline() || name == null) return;
        if (studio.open(player, name, properties, page)) return;
        studio.close(player);
        super.openMenuUnchecked(player, name, properties, page);
    }

    public void closeMenu(Player player) {
        if (!studio.close(player)) player.closeInventory();
    }
}
