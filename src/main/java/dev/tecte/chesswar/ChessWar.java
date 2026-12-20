package dev.tecte.chesswar;

import co.aikar.commands.PaperCommandManager;
import dev.tecte.chesswar.board.BoardCommand;
import dev.tecte.chesswar.board.BoardContext;
import dev.tecte.chesswar.core.SimulationEventBus;
import dev.tecte.chesswar.game.GameLifecycle;
import dev.tecte.chesswar.game.OrderingLifecycle;
import dev.tecte.chesswar.game.SelectionLifecycle;
import dev.tecte.chesswar.game.TeamRegistry;
import dev.tecte.chesswar.game.TurnLifecycle;
import dev.tecte.chesswar.game.bukkit.GameCommand;
import dev.tecte.chesswar.game.bukkit.GameView;
import dev.tecte.chesswar.game.bukkit.OrderingListener;
import dev.tecte.chesswar.game.bukkit.OrderingView;
import dev.tecte.chesswar.game.bukkit.SelectionListener;
import dev.tecte.chesswar.game.bukkit.SelectionView;
import dev.tecte.chesswar.game.bukkit.TeamListener;
import dev.tecte.chesswar.piece.PieceLifecycle;
import dev.tecte.chesswar.piece.bukkit.PieceCommand;
import dev.tecte.chesswar.piece.bukkit.PieceListener;
import dev.tecte.chesswar.piece.bukkit.PieceMobSpawner;
import dev.tecte.chesswar.piece.bukkit.PieceSessionListener;
import dev.tecte.chesswar.piece.bukkit.PieceView;
import dev.tecte.chesswar.piece.bukkit.TurnBorderView;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

public final class ChessWar extends JavaPlugin {
    private PieceView pieceView;
    private TurnBorderView turnBorderView;
    private SelectionView selectionView;
    private OrderingView orderingView;

    @Override
    public void onEnable() {
        var board = new BoardContext();
        var eventBus = new SimulationEventBus();
        var pieceLifecycle = PieceLifecycle.create(eventBus);
        var teamRegistry = new TeamRegistry();
        var selectionLifecycle = SelectionLifecycle.create(teamRegistry, eventBus);
        var orderingLifecycle = OrderingLifecycle.create(teamRegistry, eventBus);
        var turnLifecycle = TurnLifecycle.create(eventBus);
        var gameLifecycle = GameLifecycle.create(
                teamRegistry,
                selectionLifecycle,
                orderingLifecycle,
                turnLifecycle,
                eventBus
        );
        var pieceMobSpawner = new PieceMobSpawner();
        pieceView = PieceView.create(board, pieceMobSpawner, eventBus);
        turnBorderView = TurnBorderView.create(board, eventBus);
        selectionView = SelectionView.create(board, teamRegistry, pieceMobSpawner, eventBus);
        orderingView = OrderingView.create(teamRegistry, selectionLifecycle, orderingLifecycle, eventBus);
        GameView.create(selectionLifecycle, orderingLifecycle, turnLifecycle, eventBus);

        var commandManager = new PaperCommandManager(this);
        commandManager.registerCommand(new BoardCommand(board));
        commandManager.registerCommand(new PieceCommand(board, pieceLifecycle));
        commandManager.registerCommand(new GameCommand(board, pieceLifecycle, gameLifecycle, teamRegistry));

        PluginManager pluginManager = getServer().getPluginManager();
        pluginManager.registerEvents(new PieceListener(board, pieceLifecycle, gameLifecycle, turnLifecycle), this);
        pluginManager.registerEvents(new TeamListener(gameLifecycle, teamRegistry), this);
        pluginManager.registerEvents(
                new SelectionListener(gameLifecycle, teamRegistry, selectionLifecycle, selectionView),
                this
        );
        pluginManager.registerEvents(
                new OrderingListener(gameLifecycle, teamRegistry, orderingLifecycle, orderingView),
                this
        );
        pluginManager.registerEvents(
                new PieceSessionListener(pieceLifecycle, gameLifecycle, turnLifecycle, pieceView, turnBorderView),
                this
        );

        getServer().getScheduler().runTaskTimer(this, gameLifecycle::tick, 1L, 1L);
    }

    @Override
    public void onDisable() {
        if (orderingView != null) {
            orderingView.cleanup();
        }

        if (selectionView != null) {
            selectionView.cleanup();
        }

        if (turnBorderView != null) {
            turnBorderView.cleanup();
        }

        if (pieceView != null) {
            pieceView.cleanup();
        }
    }
}

