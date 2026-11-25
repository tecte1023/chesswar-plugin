package dev.tecte.chesswar.piece.bukkit;

import dev.tecte.chesswar.piece.PieceType;
import dev.tecte.chesswar.piece.Team;
import io.lumine.mythic.api.MythicProvider;
import io.lumine.mythic.api.mobs.MythicMob;
import io.lumine.mythic.bukkit.BukkitAdapter;
import io.lumine.mythic.core.mobs.ActiveMob;
import io.lumine.mythic.core.mobs.MobExecutor;
import lombok.extern.slf4j.Slf4j;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;

import java.util.UUID;

@Slf4j(topic = "ChessWar")
public final class PieceMobSpawner {
    private final MobExecutor mobManager = (MobExecutor) MythicProvider.get().getMobManager();

    public Entity spawn(final Team team, final PieceType type, final Location loc) {
        String mobId = resolveMobId(team, type);
        MythicMob mythicMob = mobManager.getMythicMob(mobId).orElse(null);
        if (mythicMob == null) {
            log.error("MythicMob 설정을 찾을 수 없습니다: mobId={}, loc={}", mobId, loc);
            return null;
        }

        ActiveMob activeMob = mythicMob.spawn(BukkitAdapter.adapt(loc), 1);
        if (activeMob == null) {
            log.error("MythicMob 소환에 실패했습니다: mobId={}, loc={}", mobId, loc);
            return null;
        }

        return activeMob.getEntity().getBukkitEntity();
    }

    public void despawn(final UUID entityId) {
        ActiveMob activeMob = mobManager.getActiveMob(entityId).orElse(null);
        if (activeMob != null) {
            activeMob.despawn();
            return;
        }

        Entity bukkitEntity = Bukkit.getEntity(entityId);
        if (bukkitEntity != null) {
            bukkitEntity.remove();
        }
    }

    private String resolveMobId(final Team team, final PieceType type) {
        String teamPrefix = team == Team.WHITE ? "White" : "Black";
        return switch (type) {
            case PAWN -> teamPrefix + "Pawn";
            case KNIGHT -> teamPrefix + "Knight";
            case BISHOP -> teamPrefix + "Bishop";
            case ROOK -> teamPrefix + "Rook";
            case QUEEN -> teamPrefix + "Queen";
            case KING -> teamPrefix + "King";
        };
    }
}
