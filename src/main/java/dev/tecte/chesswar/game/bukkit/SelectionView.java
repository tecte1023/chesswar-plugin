package dev.tecte.chesswar.game.bukkit;

import dev.tecte.chesswar.board.Barracks;
import dev.tecte.chesswar.board.BoardContext;
import dev.tecte.chesswar.core.SimulationEventBus;
import dev.tecte.chesswar.core.View;
import dev.tecte.chesswar.game.GameStopEvent;
import dev.tecte.chesswar.game.SelectionCompleteEvent;
import dev.tecte.chesswar.game.SelectionSlot;
import dev.tecte.chesswar.game.SelectionStartEvent;
import dev.tecte.chesswar.game.TeamRegistry;
import dev.tecte.chesswar.piece.PieceFormation;
import dev.tecte.chesswar.piece.PieceType;
import dev.tecte.chesswar.piece.Team;
import dev.tecte.chesswar.piece.bukkit.PieceMobSpawner;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Slf4j(topic = "ChessWar")
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class SelectionView implements View {
    private final BoardContext board;
    private final TeamRegistry teamRegistry;
    private final PieceMobSpawner mobSpawner;
    private final Map<UUID, SelectionSlot> slotsByEntityId = new HashMap<>();

    public static SelectionView create(
            final BoardContext board,
            final TeamRegistry teamRegistry,
            final PieceMobSpawner mobSpawner,
            final SimulationEventBus eventBus
    ) {
        var view = new SelectionView(board, teamRegistry, mobSpawner);

        eventBus.subscribe(SelectionStartEvent.class, view::onSelectionStart);
        eventBus.subscribe(SelectionCompleteEvent.class, view::onSelectionComplete);
        eventBus.subscribe(GameStopEvent.class, view::onGameStop);

        return view;
    }

    public void cleanup() {
        for (UUID entityId : slotsByEntityId.keySet()) {
            mobSpawner.despawn(entityId);
        }

        slotsByEntityId.clear();
    }

    void onPlayerJoin(final Player player, final Team team) {
        Barracks barracks = board.barracksOf(team);
        if (barracks.contains(player.getLocation())) {
            return;
        }

        World world = findWorld(barracks);
        if (world == null) {
            return;
        }

        player.teleport(barracks.toSpawnLoc(world));
    }

    SelectionSlot resolveSlot(final UUID entityId) {
        return slotsByEntityId.get(entityId);
    }

    boolean isDisplayEntity(final UUID entityId) {
        return slotsByEntityId.containsKey(entityId);
    }

    private void onSelectionStart(final SelectionStartEvent event) {
        setupTeamBarracks(Team.WHITE);
        setupTeamBarracks(Team.BLACK);
    }

    private void onSelectionComplete(final SelectionCompleteEvent event) {
        cleanup();
    }

    private void onGameStop(final GameStopEvent event) {
        cleanup();
    }

    private void setupTeamBarracks(final Team team) {
        Barracks barracks = board.barracksOf(team);
        World world = findWorld(barracks);
        if (world == null) {
            return;
        }

        spawnTeamDisplays(team, barracks, world);
        teleportMembers(teamRegistry.membersOf(team), barracks, world);
    }

    private void spawnTeamDisplays(final Team team, final Barracks barracks, final World world) {
        for (int file = 0; file < PieceFormation.BACK_RANK_SIZE; file++) {
            var slot = new SelectionSlot(team, file);
            PieceType type = PieceFormation.backRankAt(file);
            Location displayLoc = barracks.toDisplayLoc(file, world);

            Entity bukkitEntity = mobSpawner.spawn(team, type, displayLoc);
            if (bukkitEntity == null) {
                continue;
            }

            bukkitEntity.setInvulnerable(true);
            slotsByEntityId.put(bukkitEntity.getUniqueId(), slot);
        }
    }

    private void teleportMembers(final Set<UUID> members, final Barracks barracks, final World world) {
        Location spawnLoc = barracks.toSpawnLoc(world);
        for (UUID playerId : members) {
            Player player = Bukkit.getPlayer(playerId);
            if (player != null) {
                player.teleport(spawnLoc);
            }
        }
    }

    private World findWorld(final Barracks barracks) {
        World world = Bukkit.getWorld(barracks.worldId());
        if (world == null) {
            log.error("막사가 설치된 월드를 찾을 수 없습니다: worldId={}", barracks.worldId());
        }

        return world;
    }
}
