package dev.tecte.chesswar.game;

import dev.tecte.chesswar.core.Messages;
import dev.tecte.chesswar.piece.PieceFormation;
import dev.tecte.chesswar.piece.PieceType;
import dev.tecte.chesswar.piece.Team;
import lombok.RequiredArgsConstructor;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.UUID;

@RequiredArgsConstructor
public final class SelectionListener implements Listener {
    private final GameLifecycle gameLifecycle;
    private final TeamRegistry teamRegistry;
    private final SelectionLifecycle selectionLifecycle;
    private final SelectionView selectionView;

    @EventHandler
    public void onInteractEntity(final PlayerInteractEntityEvent event) {
        if (!gameLifecycle.isSelecting()) {
            return;
        }

        SelectionSlot slot = selectionView.resolveSlot(event.getRightClicked().getUniqueId());
        if (slot == null) {
            return;
        }

        event.setCancelled(true);

        if (event.getHand() != EquipmentSlot.HAND || event instanceof PlayerInteractAtEntityEvent) {
            return;
        }

        Player player = event.getPlayer();
        UUID playerId = player.getUniqueId();
        Team playerTeam = teamRegistry.teamOf(playerId);
        if (playerTeam == null) {
            return;
        }

        SelectionResult result = selectionLifecycle.select(playerId, playerTeam, slot);
        Component message = switch (result) {
            case SUCCESS -> Component.text(
                    formatPieceName(PieceFormation.backRankAt(slot.file())) + " 기물을 선택했습니다.",
                    NamedTextColor.GREEN
            );
            case WRONG_TEAM -> Component.text("자신의 진영 기물만 선택할 수 있습니다.", NamedTextColor.RED);
            case ALREADY_SELECTED -> Component.text("이미 선택한 기물입니다.", NamedTextColor.GRAY);
            case ALREADY_TAKEN -> Component.text("이미 다른 팀원이 선택한 기물입니다.", NamedTextColor.RED);
        };
        Messages.reply(player, message);
    }

    @EventHandler
    public void onDamage(final EntityDamageEvent event) {
        if (!gameLifecycle.isSelecting()) {
            return;
        }

        if (selectionView.isDisplayEntity(event.getEntity().getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onJoin(final PlayerJoinEvent event) {
        if (!gameLifecycle.isSelecting()) {
            return;
        }

        Player player = event.getPlayer();
        Team team = teamRegistry.teamOf(player.getUniqueId());
        if (team != null) {
            selectionView.onPlayerJoin(player, team);
        }
    }

    private String formatPieceName(final PieceType type) {
        return switch (type) {
            case PAWN -> "폰";
            case KNIGHT -> "나이트";
            case BISHOP -> "비숍";
            case ROOK -> "룩";
            case QUEEN -> "퀸";
            case KING -> "킹";
        };
    }
}
