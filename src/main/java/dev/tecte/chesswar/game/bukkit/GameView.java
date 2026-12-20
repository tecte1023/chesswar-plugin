package dev.tecte.chesswar.game.bukkit;

import dev.tecte.chesswar.core.Entity;
import dev.tecte.chesswar.core.Messages;
import dev.tecte.chesswar.core.SimulationEventBus;
import dev.tecte.chesswar.core.View;
import dev.tecte.chesswar.game.GameLifecycle;
import dev.tecte.chesswar.game.GameStopEvent;
import dev.tecte.chesswar.game.GameWinEvent;
import dev.tecte.chesswar.game.OrderingCompleteEvent;
import dev.tecte.chesswar.game.OrderingLifecycle;
import dev.tecte.chesswar.game.OrderingStartEvent;
import dev.tecte.chesswar.game.OrderingTimerShortenEvent;
import dev.tecte.chesswar.game.SelectionCompleteEvent;
import dev.tecte.chesswar.game.SelectionLifecycle;
import dev.tecte.chesswar.game.SelectionStartEvent;
import dev.tecte.chesswar.game.SelectionTimerShortenEvent;
import dev.tecte.chesswar.game.TurnLifecycle;
import dev.tecte.chesswar.game.TurnStartEvent;
import dev.tecte.chesswar.game.TurnTimeoutEvent;
import dev.tecte.chesswar.piece.PieceComponent;
import dev.tecte.chesswar.piece.PieceDeathEvent;
import dev.tecte.chesswar.piece.PieceFormation;
import dev.tecte.chesswar.piece.PlayerComponent;
import dev.tecte.chesswar.piece.Team;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;

import java.util.UUID;

@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class GameView implements View {
    private final SelectionLifecycle selectionLifecycle;
    private final OrderingLifecycle orderingLifecycle;
    private final TurnLifecycle turnLifecycle;

    public static GameView create(
            final SelectionLifecycle selectionLifecycle,
            final OrderingLifecycle orderingLifecycle,
            final TurnLifecycle turnLifecycle,
            final SimulationEventBus eventBus
    ) {
        var view = new GameView(selectionLifecycle, orderingLifecycle, turnLifecycle);

        eventBus.subscribe(SelectionStartEvent.class, view::onSelectionStart);
        eventBus.subscribe(SelectionTimerShortenEvent.class, view::onSelectionTimerShorten);
        eventBus.subscribe(SelectionCompleteEvent.class, view::onSelectionComplete);
        eventBus.subscribe(OrderingStartEvent.class, view::onOrderingStart);
        eventBus.subscribe(OrderingTimerShortenEvent.class, view::onOrderingTimerShorten);
        eventBus.subscribe(OrderingCompleteEvent.class, view::onOrderingComplete);
        eventBus.subscribe(PieceDeathEvent.class, view::onPieceDeath);
        eventBus.subscribe(TurnStartEvent.class, view::onTurnStart);
        eventBus.subscribe(TurnTimeoutEvent.class, view::onTurnTimeout);
        eventBus.subscribe(GameWinEvent.class, view::onGameWin);
        eventBus.subscribe(GameStopEvent.class, view::onGameStop);

        return view;
    }

    private void onSelectionStart(final SelectionStartEvent event) {
        String durationText = formatDuration(GameLifecycle.SELECTION_TICKS);
        Component message = Component.text(
                "기물 선택 단계가 시작되었습니다. 막사에서 원하는 기물을 우클릭해 선택하세요. (제한 시간: " + durationText + ")",
                NamedTextColor.AQUA
        );

        Messages.reply(Bukkit.getServer(), message);
    }

    private void onSelectionTimerShorten(final SelectionTimerShortenEvent event) {
        int shortenedSeconds = Math.ceilDiv(GameLifecycle.SHORTENED_SELECTION_TICKS, 20);
        Component message = Component.text(
                "모든 참가자가 기물을 선택하여 제한 시간이 " + shortenedSeconds + "초로 단축됩니다.",
                NamedTextColor.YELLOW
        );

        Messages.reply(Bukkit.getServer(), message);
    }

    private void onSelectionComplete(final SelectionCompleteEvent event) {
        Messages.reply(Bukkit.getServer(), Component.text("기물 선택이 최종 확정되었습니다.", NamedTextColor.GOLD));
        broadcastTeamAssignments(Team.WHITE);
        broadcastTeamAssignments(Team.BLACK);
    }

    private void onOrderingStart(final OrderingStartEvent event) {
        String durationText = formatDuration(GameLifecycle.ORDERING_TICKS);
        Component message = Component.text(
                "순서 조율 단계가 시작되었습니다. 번호를 클릭해 턴 순서를 정하고 준비 완료를 눌러주세요. (제한 시간: " + durationText + ")",
                NamedTextColor.AQUA
        );

        Messages.reply(Bukkit.getServer(), message);
    }

    private void onOrderingTimerShorten(final OrderingTimerShortenEvent event) {
        int shortenedSeconds = Math.ceilDiv(GameLifecycle.SHORTENED_ORDERING_TICKS, 20);
        Component message = Component.text(
                "모든 참가자가 준비를 완료하여 제한 시간이 " + shortenedSeconds + "초로 단축됩니다.",
                NamedTextColor.YELLOW
        );

        Messages.reply(Bukkit.getServer(), message);
    }

    private void onOrderingComplete(final OrderingCompleteEvent event) {
        Messages.reply(Bukkit.getServer(), Component.text("턴 순서가 최종 확정되었습니다.", NamedTextColor.GOLD));
        broadcastTeamOrders(Team.WHITE);
        broadcastTeamOrders(Team.BLACK);
    }

    private void onPieceDeath(final PieceDeathEvent event) {
        Entity piece = event.piece();
        if (!piece.hasComponent(PlayerComponent.class)) {
            return;
        }

        Team team = piece.component(PieceComponent.class).team();
        UUID playerId = piece.component(PlayerComponent.class).playerId();
        String actorName = formatActorName(team, playerId);
        Component message = Component.text(actorName + "님이 사망하여 관전 모드로 전환됩니다.", NamedTextColor.GRAY);

        Messages.reply(Bukkit.getServer(), message);
    }

    private void onTurnStart(final TurnStartEvent event) {
        Entity piece = event.piece();
        Team team = piece.component(PieceComponent.class).team();
        UUID playerId = piece.component(PlayerComponent.class).playerId();

        String actorName = formatActorName(team, playerId);
        String timerText = formatTimerText(turnLifecycle.remainingTeamTicks(team));
        Component message = Component.text(actorName + "님의 턴입니다. (" + timerText + ")", NamedTextColor.YELLOW);

        Messages.reply(Bukkit.getServer(), message);
    }

    private void onTurnTimeout(final TurnTimeoutEvent event) {
        Entity piece = event.piece();
        Team team = piece.component(PieceComponent.class).team();
        UUID playerId = piece.component(PlayerComponent.class).playerId();

        String actorName = formatActorName(team, playerId);
        Component message = Component.text(actorName + "님의 제한 시간이 초과되어 턴이 넘어갑니다.", NamedTextColor.RED);

        Messages.reply(Bukkit.getServer(), message);
    }

    private void onGameWin(final GameWinEvent event) {
        String teamName = GameMessages.teamName(event.winnerTeam());
        int endingSeconds = Math.ceilDiv(GameLifecycle.ENDING_TICKS, 20);
        Component message = Component.text(
                teamName + " 진영이 승리했습니다! " + endingSeconds + "초 후 필드가 초기화됩니다.",
                NamedTextColor.GOLD
        );

        Messages.reply(Bukkit.getServer(), message);
    }

    private void onGameStop(final GameStopEvent event) {
        Messages.reply(Bukkit.getServer(), Component.text("게임이 종료되고 필드가 초기화되었습니다.", NamedTextColor.YELLOW));
    }

    private void broadcastTeamAssignments(final Team team) {
        StringBuilder assignments = new StringBuilder();
        for (int file = 0; file < PieceFormation.BACK_RANK_SIZE; file++) {
            UUID playerId = selectionLifecycle.assignedPlayer(team, file);
            if (playerId == null) {
                continue;
            }

            if (!assignments.isEmpty()) {
                assignments.append(", ");
            }

            String playerName = GameMessages.playerName(playerId);
            String pieceName = GameMessages.pieceName(PieceFormation.backRankAt(file));
            assignments.append(playerName).append("(").append(pieceName).append(")");
        }

        if (assignments.isEmpty()) {
            return;
        }

        String line = "[" + GameMessages.teamName(team) + "] " + assignments;
        Messages.reply(Bukkit.getServer(), Component.text(line, NamedTextColor.AQUA));
    }

    private void broadcastTeamOrders(final Team team) {
        int slotCount = orderingLifecycle.slotCount(team);
        if (slotCount == 0) {
            return;
        }

        StringBuilder orders = new StringBuilder();
        for (int i = 0; i < slotCount; i++) {
            if (i > 0) {
                orders.append(" -> ");
            }

            UUID playerId = orderingLifecycle.playerAt(team, i);
            String playerName = GameMessages.playerName(playerId);
            String pieceName = GameMessages.pieceName(selectionLifecycle.assignedPiece(team, playerId));
            orders.append(i + 1).append("번 ").append(playerName).append("(").append(pieceName).append(")");
        }

        String line = "[" + GameMessages.teamName(team) + "] " + orders;
        Messages.reply(Bukkit.getServer(), Component.text(line, NamedTextColor.AQUA));
    }

    private String formatTimerText(final int remainingTicks) {
        if (remainingTicks <= 0) {
            return Math.ceilDiv(TurnLifecycle.OVERTIME_TICKS, 20) + "초 초읽기";
        }

        return "남은 시간: " + formatDuration(remainingTicks);
    }

    private String formatActorName(final Team team, final UUID playerId) {
        return "[" + GameMessages.teamName(team) + "] " + GameMessages.playerName(playerId);
    }

    private String formatDuration(final int ticks) {
        int totalSeconds = Math.ceilDiv(ticks, 20);
        int minutes = totalSeconds / 60;
        int seconds = totalSeconds % 60;

        return String.format("%02d:%02d", minutes, seconds);
    }
}
