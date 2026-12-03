package dev.aurelium.auraskills.bukkit.menus;

import ai.resourcepack.dialogs.api.ClickContext;
import ai.resourcepack.dialogs.api.DialogContainer;
import ai.resourcepack.dialogs.api.DialogEngine;
import ai.resourcepack.dialogs.api.DialogEngineAPI;
import ai.resourcepack.dialogs.api.event.DialogCloseEvent;
import ai.resourcepack.dialogs.api.event.DialogOpenEvent;
import dev.aurelium.auraskills.api.skill.Skill;
import dev.aurelium.auraskills.api.stat.Stat;
import dev.aurelium.auraskills.api.trait.Trait;
import dev.aurelium.auraskills.bukkit.AuraSkills;
import dev.aurelium.slate.action.trigger.MenuTrigger;
import dev.aurelium.slate.builder.BuiltItem;
import dev.aurelium.slate.fill.FillData;
import dev.aurelium.slate.inv.ClickableItem;
import dev.aurelium.slate.inv.ItemClickData;
import dev.aurelium.slate.inv.SmartInventory;
import dev.aurelium.slate.inv.content.InventoryContents;
import dev.aurelium.slate.inv.content.SlotPos;
import dev.aurelium.slate.item.SingleItem;
import dev.aurelium.slate.menu.LoadedMenu;
import dev.aurelium.slate.menu.MenuInventory;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;

import java.util.Arrays;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

final class AuraSkillsDialog implements Listener {
    private static final String ID = "menu2:skills";
    private static final String TICKET = "_as_ticket";
    private static final int COLUMNS = 9;
    private static final int MAX_SLOTS = 54;
    private static final int MAX_CARDS = 28;
    private static final List<String> CONTROLS = List.of(
            "back", "mythic_back", "close", "next_page", "previous_page",
            "stats", "skull", "sources", "rank", "abilities", "job", "sorter", "mythic_stat");
    private static final Map<String, String> PAGES = Map.of(
            "skills", "main", "stats", "page_2", "level_progression", "page_3",
            "leaderboard", "page_4", "sources", "page_5", "abilities", "page_6",
            "stat_info", "page_7");

    private final StudioSlate slate;
    private final AuraSkills plugin;
    private final DialogEngineAPI dialogs = DialogEngine.api();
    private final Map<UUID, Screen> screens = new ConcurrentHashMap<>();

    AuraSkillsDialog(StudioSlate slate, AuraSkills plugin) {
        this.slate = slate;
        this.plugin = plugin;
        Bukkit.getPluginManager().registerEvents(this, plugin);
        dialogs.registerAction(plugin, "auraskills:menu", this::click);
        for (int slot = 0; slot < MAX_SLOTS; slot++) {
            final int index = slot;
            registerPicture("as_slot_" + slot, screen -> index);
            if (slot < MAX_CARDS) registerPicture("as_card_" + slot, screen -> screen.cardSlot(index));
        }
        registerPicture("as_feature", screen -> screen.feature);
    }

    private void registerPicture(String name, java.util.function.ToIntFunction<Screen> position) {
        dialogs.registerContainer(plugin, name, new DialogContainer() {
                @Override
                public Inventory inventory(Player viewer) {
                    var screen = screens.get(viewer.getUniqueId());
                    if (screen == null) return null;
                    int slot = position.applyAsInt(screen);
                    return slot < 0 ? null : screen.pictures[slot];
                }

                @Override
                public boolean mayTake(Player viewer, int slot, ItemStack stack) { return false; }

                @Override
                public boolean mayPlace(Player viewer, int slot, ItemStack stack) { return false; }
        });
    }

    boolean open(Player player, String name, Map<String, Object> properties, int page) {
        String tab = PAGES.get(name);
        LoadedMenu menu = slate.getLoadedMenu(name);
        if (tab == null || menu == null || menu.size() < 1 || menu.size() * COLUMNS > MAX_SLOTS
                || !dialogs.hasPage(ID, tab) || !dialogs.canOpen(player, ID)) return false;

        UUID id = player.getUniqueId();
        Screen screen = createScreen(player, menu, properties, page);
        if (player.getOpenInventory().getTopInventory().getType() != InventoryType.CRAFTING) {
            player.closeInventory();
        }

        Screen previous = screens.put(id, screen);
        try {
            if (dialogs.openPage(player, ID, tab, Map.of(TICKET, screen.ticket))) {
                if (previous != null) finish(player, previous);
                return true;
            }
        } catch (RuntimeException failure) {
            slate.getPlugin().getLogger().log(Level.WARNING, "Could not open AuraSkills dialog " + name, failure);
        }

        if (previous == null) screens.remove(id, screen);
        else screens.replace(id, screen, previous);
        return false;
    }

    boolean close(Player player) {
        var screen = screens.get(player.getUniqueId());
        if (screen == null) return false;
        dialogs.close(player);
        if (screens.remove(player.getUniqueId(), screen)) finish(player, screen);
        return true;
    }

    private Screen createScreen(Player player, LoadedMenu config, Map<String, Object> properties, int requestedPage) {
        // The Studio surface replaces Slate's decorative fill. All configured items and callbacks are retained.
        var menu = new LoadedMenu(config.name(), config.title(), config.size(), config.items(), config.components(),
                config.formats(), FillData.empty(slate), config.options(), config.actions());
        var model = new DetachedMenu(menu, player, properties, Math.max(0, requestedPage));
        if (model.getCurrentPage() >= Math.max(1, model.getTotalPages())) {
            model = new DetachedMenu(menu, player, properties, Math.max(0, model.getTotalPages() - 1));
        }
        var shell = SmartInventory.builder().title(config.name()).size(config.size(), COLUMNS)
                .manager(slate.getInventoryManager()).provider(model).build();
        var contents = new InventoryContents.Impl(shell, null);
        var view = new MenuView(player, Bukkit.createInventory(null, config.size() * COLUMNS), config.name());
        var screen = new Screen(model, contents, view);
        model.init(player, contents);
        return screen;
    }

    @EventHandler(ignoreCancelled = true)
    public void onOpen(DialogOpenEvent event) {
        if (!ID.equals(event.getDialogId())) return;
        var screen = screens.get(event.getPlayer().getUniqueId());
        var values = event.values();
        if (screen == null || !screen.ticket.equals(values.get(TICKET))) {
            event.setCancelled(true);
            return;
        }

        var player = event.getPlayer();
        var model = screen.model;
        int pages = Math.max(1, model.getTotalPages());
        values.put("as_page", (model.getCurrentPage() + 1) + " / " + pages);
        values.put("as_has_pages", Boolean.toString(pages > 1));
        values.put("as_right_click", Boolean.toString(screen.rightClick));
        String subject = subject(model, plugin.getLocale(player));
        values.put("as_subject", dialogs.escape(ChatColor.stripColor(subject)));
        values.put("as_has_subject", Boolean.toString(!subject.isBlank()));
        for (int row = 0; row < MAX_SLOTS / COLUMNS; row++) {
            values.put("as_row_" + row, Boolean.toString(row * COLUMNS < screen.view.top.getSize()));
        }
        boolean any = false;
        for (int i = 0; i < MAX_SLOTS; i++) {
            int slot = i;
            ItemStack item = screen.contents.get(i).map(c -> c.getItem(player)).orElse(null);
            boolean present = item != null && !item.getType().isAir();
            any |= present;
            values.put("as_present_" + i, Boolean.toString(present));
            if (!present) {
                screen.pictures[slot] = null;
                if (slot < screen.view.top.getSize()) screen.view.top.setItem(slot, null);
                continue;
            }

            screen.view.top.setItem(slot, item.clone());
            if (screen.pictures[slot] == null) screen.pictures[slot] = Bukkit.createInventory(null, COLUMNS);
            screen.pictures[slot].setItem(0, item.clone());
        }
        values.put("as_has_items", Boolean.toString(any));
        arrangeCards(screen, values);
    }

    private void arrangeCards(Screen screen, Map<String, String> values) {
        var menu = screen.model.getMenu();
        String name = menu.name();
        var content = new ArrayList<Integer>();
        screen.controls.clear();
        for (int slot = 0; slot < screen.view.top.getSize(); slot++) {
            if (screen.pictures[slot] == null) continue;
            String role = screen.model.roles.get(slot);
            if (role != null && CONTROLS.contains(role)) screen.controls.putIfAbsent(role, slot);
            else content.add(slot);
        }
        var feature = switch (name) {
            case "skills" -> screen.controls.getOrDefault("stats", -1);
            case "stats" -> screen.controls.getOrDefault("skull", -1);
            case "level_progression" -> content.contains(1) ? 1 : content.contains(0) ? 0 : -1;
            case "abilities" -> content.contains(22) ? 22 : -1;
            case "stat_info" -> screen.controls.getOrDefault("mythic_stat", content.contains(8) ? 8 : -1);
            default -> -1;
        };
        screen.feature = feature;
        content.remove(Integer.valueOf(feature));
        values.put("as_has_feature", Boolean.toString(feature >= 0));
        for (String role : CONTROLS) {
            values.put("as_has_" + role, Boolean.toString(screen.controls.containsKey(role)));
        }
        if (name.equals("stat_info")) {
            values.put("as_has_back", "true");
            values.put("as_has_mythic_back", "false");
        }
        if (name.equals("level_progression") && menu.options().get("track") instanceof List<?> rawTrack) {
            var order = new HashMap<Integer, Integer>();
            for (int i = 0; i < rawTrack.size(); i++) {
                if (rawTrack.get(i) instanceof Number entry) order.put(entry.intValue(), i);
            }
            content.sort(Comparator.comparingInt(slot -> order.getOrDefault(slot, MAX_SLOTS + slot)));
        }

        int pageSize = switch (name) {
            case "stats" -> 9;
            case "level_progression" -> StudioSlate.REWARDS_PER_PAGE;
            case "leaderboard" -> 10;
            case "sources" -> 28;
            case "abilities" -> 8;
            default -> 12;
        };
        int pages = Math.max(1, (content.size() + pageSize - 1) / pageSize);
        screen.cardPage = Math.clamp(screen.cardPage, 0, pages - 1);
        int first = screen.cardPage * pageSize;
        screen.cards = List.copyOf(content.subList(first, Math.min(first + pageSize, content.size())));
        values.put("as_has_cards", Boolean.toString(!content.isEmpty()));
        values.put("as_cards_page", (screen.cardPage + 1) + " / " + pages);
        values.put("as_cards_prev", Boolean.toString(screen.cardPage > 0));
        values.put("as_cards_next", Boolean.toString(screen.cardPage + 1 < pages));
        values.put("as_cards_paginated", Boolean.toString(pages > 1));
        for (int i = 0; i < MAX_CARDS; i++) {
            int slot = screen.cardSlot(i);
            values.put("as_card_present_" + i, Boolean.toString(slot >= 0));
            if (slot >= 0) {
                var item = screen.view.top.getItem(slot);
                var meta = item.getItemMeta();
                String title = meta != null && meta.hasDisplayName()
                        ? ChatColor.stripColor(meta.getDisplayName()).strip()
                        : item.getType().name().toLowerCase(Locale.ROOT).replace('_', ' ');
                values.put("as_card_name_" + i, dialogs.escape(title));
            }
        }
    }

    private String subject(MenuInventory menu, Locale locale) {
        Object skill = menu.getProperties().get("skill");
        if (skill instanceof Skill value) return value.getDisplayName(locale, false);
        Object stat = menu.getProperties().get("stat");
        Object trait = menu.getProperties().get("trait");
        if (trait instanceof Trait value) return value.getDisplayName(locale);
        if (stat instanceof Stat value) return value.getDisplayName(locale, false);
        return "";
    }

    @EventHandler
    public void onClose(DialogCloseEvent event) {
        if (!ID.equals(event.getDialogId())) return;
        UUID id = event.getPlayer().getUniqueId();
        var screen = screens.get(id);
        if (screen != null && screen.ticket.equals(event.getValues().get(TICKET)) && screens.remove(id, screen)) {
            finish(event.getPlayer(), screen);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        var screen = screens.remove(event.getPlayer().getUniqueId());
        if (screen != null) finish(event.getPlayer(), screen);
    }

    private void finish(Player player, Screen screen) {
        screen.model.getMenu().executeActions(MenuTrigger.CLOSE, player, screen.model);
    }

    private void click(ClickContext context, String command) {
        if (!ID.equals(context.dialogId())) return;
        Player player = context.viewer();
        UUID id = player.getUniqueId();
        var screen = screens.get(id);
        if (screen == null || !screen.ticket.equals(context.get(TICKET))) return;

        if (command.equals("close")) {
            context.close();
            return;
        }
        if (command.equals("refresh")) {
            context.refresh();
            return;
        }
        if (command.equals("mode")) {
            screen.rightClick = !screen.rightClick;
            context.refresh();
            return;
        }
        if (screen.model.getMenu().name().equals("stat_info")) {
            if (command.equals("control back") || command.equals("control mythic_back")) {
                slate.openMenu(player, "stats", Map.of("previous_menu", "skills"));
                context.refresh();
                return;
            }
            if (command.equals("skills_home")) {
                slate.openMenu(player, "skills");
                context.refresh();
                return;
            }
        }
        if (command.equals("cards_previous") || command.equals("cards_next")) {
            screen.cardPage += command.equals("cards_next") ? 1 : -1;
            context.refresh();
            return;
        }

        int slot = -1;
        if (command.equals("feature")) slot = screen.feature;
        else if (command.startsWith("control ")) slot = screen.controls.getOrDefault(command.substring(8), -1);
        else if (command.startsWith("card ")) slot = screen.cardSlot(index(command.substring(5)));
        else if (command.startsWith("slot ")) slot = index(command.substring(5));
        if (slot < 0 || slot >= screen.view.top.getSize() || screen.pictures[slot] == null) return;
        ClickableItem item = screen.contents.get(slot).orElse(null);
        ItemStack displayed = screen.view.top.getItem(slot);
        if (item == null || displayed == null) return;

        screen.updateCooldowns(player);
        var type = screen.rightClick ? ClickType.RIGHT : ClickType.LEFT;
        screen.rightClick = false;
        // Invoke Slate's configured handler directly. This event is never dispatched through Bukkit.
        var event = new InventoryClickEvent(screen.view, InventoryType.SlotType.CONTAINER, slot, type, InventoryAction.NOTHING);
        item.run(new ItemClickData(event, player, displayed, SlotPos.of(slot / COLUMNS, slot % COLUMNS)));
        if (screens.get(id) == screen) context.refresh();
    }

    private static int index(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException invalid) {
            return -1;
        }
    }

    private final class DetachedMenu extends MenuInventory {
        final Map<Integer, String> roles = new HashMap<>();
        DetachedMenu(LoadedMenu menu, Player player, Map<String, Object> properties, int page) {
            super(slate, menu, player, properties, page);
        }

        @Override
        public void init(Player player, InventoryContents contents) {
            roles.clear();
            for (var row : contents.all()) Arrays.fill(row, null);
            super.init(player, contents);
        }

        @Override
        public void addSingleItemToInventory(SingleItem single, ItemStack item, List<SlotPos> positions,
                                             InventoryContents contents, Player player, BuiltItem builtItem) {
            super.addSingleItemToInventory(single, item, positions, contents, player, builtItem);
            for (SlotPos position : positions) {
                roles.put(position.getRow() * COLUMNS + position.getColumn(), single.getName());
            }
        }
    }

    private static final class Screen {
        final String ticket = UUID.randomUUID().toString();
        final DetachedMenu model;
        final InventoryContents contents;
        final MenuView view;
        final Inventory[] pictures = new Inventory[MAX_SLOTS];
        long lastAction = System.nanoTime();
        boolean rightClick;
        final Map<String, Integer> controls = new HashMap<>();
        List<Integer> cards = List.of();
        int cardPage;
        int feature = -1;

        Screen(DetachedMenu model, InventoryContents contents, MenuView view) {
            this.model = model;
            this.contents = contents;
            this.view = view;
        }

        int cardSlot(int index) {
            return index >= 0 && index < cards.size() ? cards.get(index) : -1;
        }

        void updateCooldowns(Player player) {
            long now = System.nanoTime();
            long ticks = (now - lastAction) / 50_000_000L;
            if (ticks <= 0) return;
            lastAction = now;
            for (int i = 0; i < Math.min(ticks, 20); i++) model.update(player, contents);
        }
    }

    private final class MenuView implements InventoryView {
        private final Player player;
        private final Inventory top;
        private final String originalTitle;
        private String title;
        private ItemStack cursor;

        MenuView(Player player, Inventory top, String title) {
            this.player = player;
            this.top = top;
            this.originalTitle = title;
            this.title = title;
        }

        @Override public Inventory getTopInventory() { return top; }
        @Override public Inventory getBottomInventory() { return player.getInventory(); }
        @Override public HumanEntity getPlayer() { return player; }
        @Override public InventoryType getType() { return InventoryType.CHEST; }
        @Override public void setItem(int slot, ItemStack item) {
            if (getInventory(slot) == top) top.setItem(slot, item);
        }
        @Override public ItemStack getItem(int slot) {
            return getInventory(slot) == top ? top.getItem(slot) : null;
        }
        @Override public void setCursor(ItemStack item) { cursor = item; }
        @Override public ItemStack getCursor() { return cursor; }
        @Override public Inventory getInventory(int slot) {
            return slot >= 0 && slot < top.getSize() ? top : null;
        }
        @Override public int convertSlot(int slot) { return slot; }
        @Override public InventoryType.SlotType getSlotType(int slot) {
            return getInventory(slot) == top ? InventoryType.SlotType.CONTAINER : InventoryType.SlotType.OUTSIDE;
        }
        @Override public void close() { AuraSkillsDialog.this.close(player); }
        @Override public int countSlots() { return top.getSize(); }
        @Override public boolean setProperty(Property property, int value) { return false; }
        @Override public String getTitle() { return title; }
        @Override public String getOriginalTitle() { return originalTitle; }
        @Override public void setTitle(String title) { this.title = title; }
    }
}
