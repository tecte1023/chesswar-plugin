package dev.tecte.chesswar.game.bukkit;

import dev.tecte.chesswar.core.SimulationEventBus;
import dev.tecte.chesswar.core.View;
import dev.tecte.chesswar.game.GameStopEvent;
import dev.tecte.chesswar.game.OrderUpdateEvent;
import dev.tecte.chesswar.game.OrderingCompleteEvent;
import dev.tecte.chesswar.game.OrderingLifecycle;
import dev.tecte.chesswar.game.OrderingStartEvent;
import dev.tecte.chesswar.game.SelectionLifecycle;
import dev.tecte.chesswar.game.TeamRegistry;
import dev.tecte.chesswar.piece.Team;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class OrderingView implements View {
    private static final int GUI_SIZE = 27;
    private static final int ORDER_SLOT_START = 9;
    private static final int READY_SLOT = 22;

    private final TeamRegistry teamRegistry;
    private final SelectionLifecycle selectionLifecycle;
    private final OrderingLifecycle orderingLifecycle;
    private final Map<Team, Inventory> inventories = new EnumMap<>(Team.class);

    public static OrderingView create(
            final TeamRegistry teamRegistry,
            final SelectionLifecycle selectionLifecycle,
            final OrderingLifecycle orderingLifecycle,
            final SimulationEventBus eventBus
    ) {
        var view = new OrderingView(teamRegistry, selectionLifecycle, orderingLifecycle);

        eventBus.subscribe(OrderingStartEvent.class, view::onOrderingStart);
        eventBus.subscribe(OrderUpdateEvent.class, view::onOrderUpdate);
        eventBus.subscribe(OrderingCompleteEvent.class, view::onOrderingComplete);
        eventBus.subscribe(GameStopEvent.class, view::onGameStop);

        return view;
    }

    public void cleanup() {
        List<Inventory> activeInventories = new ArrayList<>(inventories.values());
        inventories.clear();

        for (Inventory inventory : activeInventories) {
            List<HumanEntity> viewers = new ArrayList<>(inventory.getViewers());
            for (HumanEntity viewer : viewers) {
                viewer.closeInventory();
            }
        }
    }

    void open(final Player player, final Team team) {
        player.openInventory(inventories.get(team));
    }

    Team resolveTeam(final Inventory inventory) {
        for (Map.Entry<Team, Inventory> entry : inventories.entrySet()) {
            if (entry.getValue().equals(inventory)) {
                return entry.getKey();
            }
        }

        return null;
    }

    boolean isReadySlot(final int rawSlot) {
        return rawSlot == READY_SLOT;
    }

    int resolveOrderIndex(final Team team, final int rawSlot) {
        int orderIndex = rawSlot - ORDER_SLOT_START;
        if (orderIndex < 0 || orderIndex >= orderingLifecycle.slotCount(team)) {
            return -1;
        }

        return orderIndex;
    }

    private void onOrderingStart(final OrderingStartEvent event) {
        setupTeamInventory(Team.WHITE);
        setupTeamInventory(Team.BLACK);
    }

    private void onOrderUpdate(final OrderUpdateEvent event) {
        renderTeamInventory(event.team());
    }

    private void onOrderingComplete(final OrderingCompleteEvent event) {
        cleanup();
    }

    private void onGameStop(final GameStopEvent event) {
        cleanup();
    }

    private void setupTeamInventory(final Team team) {
        Set<UUID> members = teamRegistry.membersOf(team);
        if (members.isEmpty()) {
            return;
        }

        Component title = Component.text(GameMessages.teamName(team) + " 진영 턴 순서 조율");
        Inventory inventory = Bukkit.createInventory(null, GUI_SIZE, title);
        inventories.put(team, inventory);
        renderTeamInventory(team);

        for (UUID memberId : members) {
            Player player = Bukkit.getPlayer(memberId);
            if (player != null) {
                player.openInventory(inventory);
            }
        }
    }

    private void renderTeamInventory(final Team team) {
        Inventory inventory = inventories.get(team);
        int slotCount = orderingLifecycle.slotCount(team);

        for (int i = 0; i < slotCount; i++) {
            UUID ownerId = orderingLifecycle.playerAt(team, i);
            inventory.setItem(ORDER_SLOT_START + i, createOrderSlotItem(team, i, ownerId));
        }

        int readyCount = orderingLifecycle.readyCount(team);
        inventory.setItem(READY_SLOT, createReadyItem(readyCount, slotCount));
    }

    private ItemStack createOrderSlotItem(final Team team, final int orderIndex, final UUID ownerId) {
        int orderNumber = orderIndex + 1;

        if (ownerId == null) {
            return createNamedItem(
                    Material.GRAY_STAINED_GLASS_PANE,
                    orderNumber + "번 순서 (비어 있음)",
                    NamedTextColor.GRAY
            );
        }

        boolean ready = orderingLifecycle.isReady(ownerId);
        Material material = ready ? Material.LIME_STAINED_GLASS_PANE : Material.YELLOW_STAINED_GLASS_PANE;
        NamedTextColor color = ready ? NamedTextColor.GREEN : NamedTextColor.YELLOW;
        String statusText = ready ? "준비 완료" : "조율 중";
        String playerName = GameMessages.playerName(ownerId);
        String pieceName = GameMessages.pieceName(selectionLifecycle.assignedPiece(team, ownerId));
        String label = orderNumber + "번: " + playerName + " (" + pieceName + ") [" + statusText + "]";

        return createNamedItem(material, label, color);
    }

    private ItemStack createReadyItem(final int readyCount, final int slotCount) {
        boolean allReady = readyCount == slotCount;
        Material material = allReady ? Material.EMERALD : Material.CLOCK;
        NamedTextColor color = allReady ? NamedTextColor.GREEN : NamedTextColor.GOLD;
        String label = "준비 완료 (" + readyCount + "/" + slotCount + ")";

        return createNamedItem(material, label, color);
    }

    private ItemStack createNamedItem(final Material material, final String label, final NamedTextColor color) {
        var item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.text(label, color).decoration(TextDecoration.ITALIC, false));
            item.setItemMeta(meta);
        }

        return item;
    }
}
