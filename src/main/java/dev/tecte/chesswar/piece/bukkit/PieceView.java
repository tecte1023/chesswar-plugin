package dev.tecte.chesswar.piece.bukkit;

import dev.tecte.chesswar.board.BoardContext;
import dev.tecte.chesswar.board.GridComponent;
import dev.tecte.chesswar.core.Entity;
import dev.tecte.chesswar.core.SimulationEventBus;
import dev.tecte.chesswar.core.View;
import dev.tecte.chesswar.game.GameStartEvent;
import dev.tecte.chesswar.game.TurnTimeoutEvent;
import dev.tecte.chesswar.piece.CombatComponent;
import dev.tecte.chesswar.piece.PieceBindEvent;
import dev.tecte.chesswar.piece.PieceClearEvent;
import dev.tecte.chesswar.piece.PieceComponent;
import dev.tecte.chesswar.piece.PieceDeathEvent;
import dev.tecte.chesswar.piece.PieceMoveEvent;
import dev.tecte.chesswar.piece.PieceSpawnEvent;
import dev.tecte.chesswar.piece.PiecesSpawnEvent;
import dev.tecte.chesswar.piece.PlayerComponent;
import dev.tecte.chesswar.piece.Team;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Slf4j(topic = "ChessWar")
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class PieceView implements View {
    private final BoardContext board;
    private final PieceMobSpawner mobSpawner;
    private final Map<Integer, UUID> visualEntities = new HashMap<>();
    private final Set<UUID> spectatingPlayers = new HashSet<>();

    public static PieceView create(
            final BoardContext board,
            final PieceMobSpawner mobSpawner,
            final SimulationEventBus eventBus
    ) {
        var view = new PieceView(board, mobSpawner);

        eventBus.subscribe(PieceSpawnEvent.class, view::onPieceSpawn);
        eventBus.subscribe(PiecesSpawnEvent.class, view::onPiecesSpawn);
        eventBus.subscribe(PieceBindEvent.class, view::onPieceBind);
        eventBus.subscribe(PieceMoveEvent.class, view::onPieceMove);
        eventBus.subscribe(PieceDeathEvent.class, view::onPieceDeath);
        eventBus.subscribe(PieceClearEvent.class, view::onPieceClear);
        eventBus.subscribe(GameStartEvent.class, view::onGameStart);
        eventBus.subscribe(TurnTimeoutEvent.class, view::onTurnTimeout);

        return view;
    }

    public void cleanup() {
        restoreSpectators();

        for (UUID visualId : visualEntities.values()) {
            despawnVisual(visualId);
        }

        visualEntities.clear();
    }

    void onPlayerQuit(final Player player) {
        UUID playerId = player.getUniqueId();
        if (visualEntities.containsValue(playerId)) {
            resetPlayerAttributes(player);
        }

        if (spectatingPlayers.contains(playerId)) {
            player.setGameMode(GameMode.SURVIVAL);
        }
    }

    void onPlayerJoin(final Player player, final Entity boundPiece) {
        if (spectatingPlayers.contains(player.getUniqueId())) {
            player.setGameMode(GameMode.SPECTATOR);
            return;
        }

        if (boundPiece == null || boundPiece.component(CombatComponent.class).isDead()) {
            return;
        }

        applyPieceAttributes(player, boundPiece);

        if (!board.isSetup()) {
            return;
        }

        World world = findWorld();
        if (world != null) {
            syncEntityLocation(player, boundPiece, world);
        }
    }

    private void onPieceSpawn(final PieceSpawnEvent event) {
        World world = findWorld();
        if (world == null) {
            return;
        }

        spawnVisual(event.piece(), world);
    }

    private void onPiecesSpawn(final PiecesSpawnEvent event) {
        World world = findWorld();
        if (world == null) {
            return;
        }

        List<Entity> pieces = event.pieces();
        for (Entity piece : pieces) {
            spawnVisual(piece, world);
        }
    }

    private void onPieceBind(final PieceBindEvent event) {
        World world = findWorld();
        if (world == null) {
            return;
        }

        Entity piece = event.piece();
        UUID playerId = piece.component(PlayerComponent.class).playerId();
        Player player = Bukkit.getPlayer(playerId);
        if (player == null) {
            log.warn("배정된 플레이어가 오프라인 상태여서 텔레포트할 수 없습니다: pieceId={}, playerId={}", piece.id(), playerId);
            return;
        }

        var pieceComponent = piece.component(PieceComponent.class);
        var gridComponent = piece.component(GridComponent.class);
        Location loc = toTileLoc(gridComponent, pieceComponent.team(), world);

        player.teleport(loc);
        applyPieceAttributes(player, piece);

        UUID oldVisualId = visualEntities.put(piece.id(), playerId);
        if (oldVisualId != null) {
            despawnVisual(oldVisualId);
        }
    }

    private void onPieceMove(final PieceMoveEvent event) {
        World world = findWorld();
        if (world == null) {
            return;
        }

        syncPieceLocation(event.piece(), world);
    }

    private void onPieceDeath(final PieceDeathEvent event) {
        Entity piece = event.piece();
        UUID visualId = visualEntities.remove(piece.id());
        if (visualId == null) {
            log.warn("사망한 기물의 엔티티 정보를 찾을 수 없습니다: pieceId={}", piece.id());
            return;
        }

        org.bukkit.entity.Entity bukkitEntity = Bukkit.getEntity(visualId);
        if (bukkitEntity instanceof Player player) {
            resetPlayerAttributes(player);
            player.setGameMode(GameMode.SPECTATOR);
            spectatingPlayers.add(player.getUniqueId());
        }
    }

    private void onPieceClear(final PieceClearEvent event) {
        cleanup();
    }

    private void onGameStart(final GameStartEvent event) {
        World world = findWorld();
        if (world == null) {
            return;
        }

        for (Entity piece : event.pieces()) {
            syncPieceLocation(piece, world);
        }
    }

    private void onTurnTimeout(final TurnTimeoutEvent event) {
        World world = findWorld();
        if (world == null) {
            return;
        }

        syncPieceLocation(event.piece(), world);
    }

    private void restoreSpectators() {
        for (UUID playerId : spectatingPlayers) {
            Player player = Bukkit.getPlayer(playerId);
            if (player != null) {
                player.setGameMode(GameMode.SURVIVAL);
            }
        }

        spectatingPlayers.clear();
    }

    private void spawnVisual(final Entity piece, final World world) {
        var pieceComponent = piece.component(PieceComponent.class);
        var gridComponent = piece.component(GridComponent.class);
        Location loc = toTileLoc(gridComponent, pieceComponent.team(), world);

        org.bukkit.entity.Entity bukkitEntity = mobSpawner.spawn(pieceComponent.team(), pieceComponent.type(), loc);
        if (bukkitEntity == null) {
            return;
        }

        if (bukkitEntity instanceof LivingEntity livingEntity) {
            applyPieceAttributes(livingEntity, piece);
        }

        visualEntities.put(piece.id(), bukkitEntity.getUniqueId());
    }

    private void syncPieceLocation(final Entity piece, final World world) {
        UUID visualId = visualEntities.get(piece.id());
        if (visualId == null) {
            log.warn("기물 엔티티 정보를 찾을 수 없습니다: pieceId={}", piece.id());
            return;
        }

        org.bukkit.entity.Entity bukkitEntity = Bukkit.getEntity(visualId);
        if (bukkitEntity == null) {
            log.warn("기물 엔티티를 월드에서 찾을 수 없습니다: pieceId={}, visualId={}", piece.id(), visualId);
            return;
        }

        syncEntityLocation(bukkitEntity, piece, world);
    }

    private void syncEntityLocation(final org.bukkit.entity.Entity bukkitEntity, final Entity piece, final World world) {
        var pieceComponent = piece.component(PieceComponent.class);
        var gridComponent = piece.component(GridComponent.class);
        Location loc = board.toWorldPos(gridComponent.gridPos()).toLocation(world);

        if (bukkitEntity instanceof Player) {
            loc.setYaw(bukkitEntity.getYaw());
            loc.setPitch(bukkitEntity.getPitch());
        } else {
            loc.setYaw(resolveTeamYaw(pieceComponent.team()));
        }

        bukkitEntity.teleport(loc);
    }

    private void applyPieceAttributes(final LivingEntity livingEntity, final Entity piece) {
        var combatComponent = piece.component(CombatComponent.class);
        AttributeInstance maxHealthAttr = livingEntity.getAttribute(Attribute.MAX_HEALTH);
        if (maxHealthAttr == null) {
            return;
        }

        maxHealthAttr.setBaseValue(combatComponent.maxHp());
        livingEntity.setHealth(combatComponent.hp());
    }

    private void despawnVisual(final UUID visualId) {
        org.bukkit.entity.Entity bukkitEntity = Bukkit.getEntity(visualId);
        if (bukkitEntity instanceof Player player) {
            resetPlayerAttributes(player);
            return;
        }

        mobSpawner.despawn(visualId);
    }

    private void resetPlayerAttributes(final Player player) {
        AttributeInstance maxHealthAttr = player.getAttribute(Attribute.MAX_HEALTH);
        if (maxHealthAttr == null) {
            return;
        }

        double defaultMaxHp = maxHealthAttr.getDefaultValue();
        maxHealthAttr.setBaseValue(defaultMaxHp);
        player.setHealth(defaultMaxHp);
    }

    private Location toTileLoc(final GridComponent gridComponent, final Team team, final World world) {
        Location loc = board.toWorldPos(gridComponent.gridPos()).toLocation(world);
        loc.setYaw(resolveTeamYaw(team));
        return loc;
    }

    private float resolveTeamYaw(final Team team) {
        return team == Team.WHITE ? board.yaw() : board.oppositeYaw();
    }

    private World findWorld() {
        World world = Bukkit.getWorld(board.worldId());
        if (world == null) {
            log.error("체스판이 설치된 월드를 찾을 수 없습니다: worldId={}", board.worldId());
        }

        return world;
    }
}
