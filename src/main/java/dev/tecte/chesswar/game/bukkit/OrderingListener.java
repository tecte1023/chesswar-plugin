package dev.tecte.chesswar.game.bukkit;

import dev.tecte.chesswar.core.Messages;
import dev.tecte.chesswar.game.GameLifecycle;
import dev.tecte.chesswar.game.OrderReadyResult;
import dev.tecte.chesswar.game.OrderSlotResult;
import dev.tecte.chesswar.game.OrderingLifecycle;
import dev.tecte.chesswar.game.TeamRegistry;
import dev.tecte.chesswar.piece.Team;
import lombok.RequiredArgsConstructor;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;

import java.util.UUID;

@RequiredArgsConstructor
public final class OrderingListener implements Listener {
    private static final Component REOPEN_GUIDE_MESSAGE = Component.text(
            "[F] 키를 눌러 순서 조율 창을 다시 열 수 있습니다.",
            NamedTextColor.YELLOW
    );

    private final GameLifecycle gameLifecycle;
    private final TeamRegistry teamRegistry;
    private final OrderingLifecycle orderingLifecycle;
    private final OrderingView orderingView;

    @EventHandler
    public void onInventoryClick(final InventoryClickEvent event) {
        if (!gameLifecycle.isOrdering()) {
            return;
        }

        Team guiTeam = orderingView.resolveTeam(event.getView().getTopInventory());
        if (guiTeam == null) {
            return;
        }

        event.setCancelled(true);

        ClickType click = event.getClick();
        if (click != ClickType.LEFT) {
            if (click == ClickType.SWAP_OFFHAND && event.getWhoClicked() instanceof Player player) {
                player.updateInventory();
            }

            return;
        }

        HumanEntity clicker = event.getWhoClicked();
        UUID playerId = clicker.getUniqueId();
        if (teamRegistry.teamOf(playerId) != guiTeam) {
            return;
        }

        int rawSlot = event.getRawSlot();
        if (orderingView.isReadySlot(rawSlot)) {
            handleReadyToggle(clicker, playerId);
            return;
        }

        int orderIndex = orderingView.resolveOrderIndex(guiTeam, rawSlot);
        if (orderIndex >= 0) {
            handleSlotToggle(clicker, playerId, orderIndex);
        }
    }

    @EventHandler
    public void onInventoryDrag(final InventoryDragEvent event) {
        if (!gameLifecycle.isOrdering()) {
            return;
        }

        if (orderingView.resolveTeam(event.getView().getTopInventory()) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onInventoryClose(final InventoryCloseEvent event) {
        if (!gameLifecycle.isOrdering()) {
            return;
        }

        if (orderingView.resolveTeam(event.getView().getTopInventory()) != null) {
            Messages.reply(event.getPlayer(), REOPEN_GUIDE_MESSAGE);
        }
    }

    @EventHandler
    public void onSwapHandItems(final PlayerSwapHandItemsEvent event) {
        if (!gameLifecycle.isOrdering()) {
            return;
        }

        Player player = event.getPlayer();
        Team team = teamRegistry.teamOf(player.getUniqueId());
        if (team == null) {
            return;
        }

        event.setCancelled(true);
        orderingView.open(player, team);
    }

    @EventHandler
    public void onJoin(final PlayerJoinEvent event) {
        if (!gameLifecycle.isOrdering()) {
            return;
        }

        Player player = event.getPlayer();
        if (teamRegistry.teamOf(player.getUniqueId()) != null) {
            Messages.reply(player, REOPEN_GUIDE_MESSAGE);
        }
    }

    private void handleReadyToggle(final HumanEntity clicker, final UUID playerId) {
        OrderReadyResult result = orderingLifecycle.toggleReady(playerId);
        Component message = switch (result) {
            case READY -> Component.text("순서 준비를 완료했습니다.", NamedTextColor.GREEN);
            case UNREADY -> Component.text("순서 준비를 해제했습니다.", NamedTextColor.YELLOW);
            case UNASSIGNED -> Component.text("먼저 자신의 행동 순서를 선택해주세요.", NamedTextColor.RED);
        };

        Messages.reply(clicker, message);
    }

    private void handleSlotToggle(final HumanEntity clicker, final UUID playerId, final int orderIndex) {
        OrderSlotResult result = orderingLifecycle.toggleSlot(playerId, orderIndex);
        int orderNumber = orderIndex + 1;
        Component message = switch (result) {
            case CLAIMED -> Component.text(orderNumber + "번 순서를 선택했습니다.", NamedTextColor.GREEN);
            case RELEASED -> Component.text(orderNumber + "번 순서 선택을 해제했습니다.", NamedTextColor.YELLOW);
            case ALREADY_TAKEN -> Component.text("이미 다른 팀원이 선택한 순서입니다.", NamedTextColor.RED);
        };

        Messages.reply(clicker, message);
    }
}
