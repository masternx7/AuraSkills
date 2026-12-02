package dev.aurelium.auraskills.bukkit.menus;

import dev.aurelium.auraskills.bukkit.AuraSkills;
import dev.aurelium.slate.Slate;
import dev.aurelium.slate.option.SlateOptions;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.logging.Level;

public final class StudioSlate extends Slate {
    private final AuraSkillsDialog studio;

    public StudioSlate(AuraSkills plugin, SlateOptions options) {
        super(plugin, options);
        studio = new AuraSkillsDialog(this, plugin);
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
