package com.rd184.chessduo

import android.app.AlertDialog
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.graphics.Typeface
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.setPadding
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square
import com.github.bhlangonijr.chesslib.move.Move
import org.json.JSONObject
import java.io.BufferedReader
import java.io.PrintWriter
import java.net.ServerSocket
import java.net.Socket
import java.net.NetworkInterface
import java.util.Collections
import java.util.concurrent.Executors

/** GridLayout that always measures to a square while respecting its available area. */
private class SquareGridLayout(context: android.content.Context) : GridLayout(context) {
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val availableWidth = MeasureSpec.getSize(widthMeasureSpec)
        val availableHeight = MeasureSpec.getSize(heightMeasureSpec)
        val side = minOf(availableWidth, availableHeight)
        val exactSide = MeasureSpec.makeMeasureSpec(side, MeasureSpec.EXACTLY)
        super.onMeasure(exactSide, exactSide)
    }
}

class MainActivity : AppCompatActivity() {
    private val engine = Board()
    private val executor = Executors.newCachedThreadPool()
    private lateinit var root: LinearLayout
    private lateinit var boardGrid: SquareGridLayout
    private lateinit var status: TextView
    private lateinit var history: TextView
    private lateinit var connection: TextView
    private lateinit var squares: Array<TextView>
    private var selected: Square? = null
    private var flipped = false
    private var mode = Mode.NONE
    private var mySide = Side.WHITE
    private var server: ServerSocket? = null
    private var socket: Socket? = null
    private var writer: PrintWriter? = null
    private var peerReader: BufferedReader? = null
    private var guestConnected = false
    private val moveLog = mutableListOf<String>()
    private val pieceGlyph = mapOf(
        Piece.WHITE_KING to "♔", Piece.WHITE_QUEEN to "♕", Piece.WHITE_ROOK to "♖", Piece.WHITE_BISHOP to "♗", Piece.WHITE_KNIGHT to "♘", Piece.WHITE_PAWN to "♙",
        Piece.BLACK_KING to "♚", Piece.BLACK_QUEEN to "♛", Piece.BLACK_ROOK to "♜", Piece.BLACK_BISHOP to "♝", Piece.BLACK_KNIGHT to "♞", Piece.BLACK_PAWN to "♟"
    )
    private enum class Mode { NONE, LOCAL, HOST, GUEST }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showMenu()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun text(value: String, size: Float = 16f, color: Int = 0xFF26352D.toInt()): TextView = TextView(this).apply {
        text = value; textSize = size; setTextColor(color); gravity = Gravity.CENTER; setPadding(dp(8))
    }
    private fun button(value: String, action: () -> Unit): Button = Button(this).apply {
        text = value; isAllCaps = false; setOnClickListener { action() }
    }
    private fun base(title: String): LinearLayout {
        root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16)); setBackgroundColor(0xFFF4F1E8.toInt()) }
        root.addView(text(title, 28f, 0xFF1B4332.toInt()), LinearLayout.LayoutParams(-1, dp(64)))
        setContentView(root)
        return root
    }

    private fun showMenu() {
        mode = Mode.NONE
        base("CHESS DUO")
        root.addView(text("Two players. One board. No computer opponents.", 14f))
        root.addView(button("Local Multiplayer", ::startLocal), LinearLayout.LayoutParams(-1, dp(58)))
        root.addView(button("Hotspot Multiplayer", ::showNetworkMenu), LinearLayout.LayoutParams(-1, dp(58)))
        root.addView(button("About", {
            AlertDialog.Builder(this).setTitle("About Chess Duo").setMessage("Offline two-player chess. Local network games use one Android device as the host.").setPositiveButton("OK", null).show()
        }), LinearLayout.LayoutParams(-1, dp(58)))
        root.addView(text("Chess rules powered by Chesslib. Internet is not required for gameplay.", 12f))
    }

    private fun showNetworkMenu() {
        base("HOTSPOT MULTIPLAYER")
        root.addView(text("Connect both Android devices to the same Wi-Fi network or to the host phone's hotspot.", 14f))
        root.addView(button("Create Game (Host)", ::startHost), LinearLayout.LayoutParams(-1, dp(58)))
        root.addView(button("Join Game", ::joinDialog), LinearLayout.LayoutParams(-1, dp(58)))
        root.addView(button("Back", ::showMenu))
    }

    private fun startLocal() {
        mode = Mode.LOCAL; mySide = Side.WHITE; resetBoard(); showGame()
    }

    private fun startHost() {
        mode = Mode.HOST; mySide = Side.WHITE; resetBoard(); showGame()
        connection.text = "Starting host on TCP port 39876…"
        executor.execute {
            try {
                server = ServerSocket(39876)
                val ip = localIpv4() ?: "Check your hotspot network details"
                runOnUiThread { connection.text = "Waiting for guest • Host IP: $ip • Port: 39876" }
                val accepted = server!!.accept()
                socket = accepted
                writer = PrintWriter(accepted.getOutputStream(), true)
                peerReader = accepted.getInputStream().bufferedReader()
                guestConnected = true
                sendSnapshot()
                runOnUiThread { connection.text = "Guest connected • You are White"; renderBoard() }
                networkReadLoop(host = true)
            } catch (e: Exception) { runOnUiThread { connection.text = "Host stopped: ${e.message ?: "connection error"}" } }
        }
    }

    private fun joinDialog() {
        val input = EditText(this).apply { hint = "Host IP address (e.g. 192.168.43.1)" }
        AlertDialog.Builder(this).setTitle("Join Game").setView(input)
            .setPositiveButton("Connect") { _, _ -> connectGuest(input.text.toString().trim()) }
            .setNegativeButton("Cancel", null).show()
    }

    private fun connectGuest(ip: String) {
        if (ip.isBlank()) { toast("Enter the host IP address"); return }
        mode = Mode.GUEST; mySide = Side.BLACK; resetBoard(); showGame()
        connection.text = "Connecting to $ip:39876…"
        executor.execute {
            try {
                val s = Socket(ip, 39876); s.tcpNoDelay = true; socket = s
                writer = PrintWriter(s.getOutputStream(), true); peerReader = s.getInputStream().bufferedReader()
                runOnUiThread { connection.text = "Connected • You are Black" }
                networkReadLoop(host = false)
            } catch (e: Exception) { runOnUiThread { connection.text = "Could not connect: ${e.message}" } }
        }
    }

    private fun networkReadLoop(host: Boolean) {
        try {
            while (true) {
                val line = peerReader?.readLine() ?: break
                if (host) {
                    val p = line.split('|')
                    if (p.size >= 4 && p[0] == "MOVE") {
                        val from = runCatching { Square.valueOf(p[1].uppercase()) }.getOrNull()
                        val to = runCatching { Square.valueOf(p[2].uppercase()) }.getOrNull()
                        val promotion = p[3].uppercase()
                        if (from != null && to != null) {
                            synchronized(engine) {
                                if (engine.sideToMove == Side.BLACK) {
                                    val legal = engine.legalMoves().firstOrNull { it.from == from && it.to == to && (it.promotion == Piece.NONE || it.promotion.name.endsWith(promotion)) }
                                    if (legal != null && engine.doMove(legal, true)) { moveLog.add("${p[1]}-${p[2]}"); sendSnapshot() }
                                }
                            }
                            runOnUiThread { renderBoard() }
                        }
                    }
                } else if (line.startsWith("STATE|")) {
                    val data = JSONObject(line.substringAfter("STATE|"))
                    synchronized(engine) { engine.loadFromFen(data.getString("fen")) }
                    runOnUiThread {
                        connection.text = if (data.optBoolean("connected", true)) "Connected • You are Black" else "Host disconnected"
                        status.text = data.optString("status", "Game synchronized")
                        renderBoard()
                    }
                }
            }
        } catch (_: Exception) { }
        runOnUiThread { connection.text = "Disconnected • Return to menu or reconnect" }
    }

    private fun sendSnapshot() {
        val payload = JSONObject().put("fen", engine.fen).put("status", gameStatus()).put("connected", true)
        writer?.println("STATE|$payload")
    }

    private fun localIpv4(): String? = try {
        Collections.list(NetworkInterface.getNetworkInterfaces()).flatMap { Collections.list(it.inetAddresses) }
            .firstOrNull { !it.isLoopbackAddress && it.hostAddress?.contains(':') == false }?.hostAddress
    } catch (_: Exception) { null }

    private fun showGame() {
        base("CHESS DUO")
        connection = text(if (mode == Mode.LOCAL) "Local game • Offline" else "Network starting…", 13f)
        root.addView(connection)
        status = text("White to move", 17f, 0xFF1B4332.toInt())
        root.addView(status)
        // The board is measured as a square: its side is the smaller of the
        // available width and height. This prevents tall rectangular boards.
        boardGrid = SquareGridLayout(this).apply {
            rowCount = 8
            columnCount = 8
            alignmentMode = GridLayout.ALIGN_BOUNDS
            useDefaultMargins = false
            setBackgroundColor(0xFF394B3F.toInt())
            setPadding(dp(2))
        }
        root.addView(boardGrid, LinearLayout.LayoutParams(-1, 0, 1f).apply { gravity = Gravity.CENTER })
        squares = Array(64) { i ->
            TextView(this).apply {
                gravity = Gravity.CENTER
                includeFontPadding = false
                setPadding(0)
                textSize = 42f
                typeface = Typeface.create("serif", Typeface.BOLD)
                setTextColor(Color.BLACK)
                isClickable = true
                isFocusable = true
                setOnClickListener { onSquareTap(i) }
            }
        }
        squares.forEach { boardGrid.addView(it, GridLayout.LayoutParams().apply { width = 0; height = 0; rowSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f); columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f) }) }
        root.addView(text("Move history", 15f))
        history = text("No moves yet", 12f)
        root.addView(history)
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        actions.addView(button("Rotate") { flipped = !flipped; renderBoard() }, LinearLayout.LayoutParams(0, dp(48), 1f))
        actions.addView(button("Undo") { undoMove() }, LinearLayout.LayoutParams(0, dp(48), 1f))
        actions.addView(button("Restart") { confirmRestart() }, LinearLayout.LayoutParams(0, dp(48), 1f))
        actions.addView(button("Menu") { confirmExit() }, LinearLayout.LayoutParams(0, dp(48), 1f))
        root.addView(actions)
        renderBoard()
    }

    private fun onSquareTap(index: Int) {
        if (mode == Mode.GUEST && engine.sideToMove != Side.BLACK) return
        if (mode == Mode.HOST && engine.sideToMove != Side.WHITE) return
        val square = squareAt(index)
        val current = selected
        if (current == null) {
            val piece = engine.getPiece(square)
            if (piece != Piece.NONE && piece.pieceSide == engine.sideToMove) { selected = square; renderBoard() }
            return
        }
        if (current == square) { selected = null; renderBoard(); return }
        val choices = engine.legalMoves().filter { it.from == current && it.to == square }
        if (choices.isEmpty()) {
            val piece = engine.getPiece(square)
            selected = if (piece != Piece.NONE && piece.pieceSide == engine.sideToMove) square else null
            renderBoard(); return
        }
        val promotionChoices = choices.filter { it.promotion != Piece.NONE }
        if (promotionChoices.isNotEmpty()) {
            val labels = arrayOf("Queen", "Rook", "Bishop", "Knight")
            val selectedMoves = labels.mapNotNull { label -> promotionChoices.firstOrNull { it.promotion.name.endsWith(label.uppercase()) } }
            AlertDialog.Builder(this).setTitle("Promote pawn").setItems(labels) { _, which -> performMove(selectedMoves.getOrNull(which) ?: promotionChoices.first()) }.show()
        } else performMove(choices.first())
    }

    private fun performMove(move: Move) {
        synchronized(engine) {
            if (!engine.doMove(move, true)) { selected = null; renderBoard(); return }
            moveLog.add("${move.from}-${move.to}")
            selected = null
            if (mode == Mode.GUEST) writer?.println("MOVE|${move.from}|${move.to}|${move.promotion.name.substringAfterLast('_')}")
            if (mode == Mode.HOST) sendSnapshot()
        }
        renderBoard()
    }

    private fun squareAt(index: Int): Square {
        val row = index / 8; val col = index % 8
        val r = if (flipped) row else 7 - row
        val c = if (flipped) 7 - col else col
        return Square.values().first { it.ordinal == r * 8 + c }
    }

    private fun renderBoard() {
        if (!::squares.isInitialized) return
        val legal = selected?.let { from -> engine.legalMoves().filter { it.from == from }.map { it.to }.toSet() } ?: emptySet()
        for (i in 0 until 64) {
            val sq = squareAt(i); val piece = engine.getPiece(sq)
            val row = i / 8; val col = i % 8
            val light = (row + col) % 2 == 0
            val bg = when {
                selected == sq -> 0xFFE9C46A.toInt()
                sq in legal -> 0xFFA3B18A.toInt()
                light -> 0xFFF0D9B5.toInt()
                else -> 0xFF769656.toInt()
            }
            squares[i].background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                setColor(bg)
                setStroke(dp(0), Color.TRANSPARENT)
            }
            squares[i].text = pieceGlyph[piece] ?: ""
            val isWhitePiece = piece != Piece.NONE && piece.name.startsWith("WHITE")
            squares[i].setTextColor(if (isWhitePiece) 0xFFFFF8E8.toInt() else 0xFF172019.toInt())
            // A soft contrasting shadow keeps ivory and dark pieces legible
            // on both board colors without changing the chess position logic.
            squares[i].setShadowLayer(
                dp(1).toFloat(), 0f, dp(1).toFloat(),
                if (isWhitePiece) 0x99000000.toInt() else 0x99FFFFFF.toInt()
            )
        }
        status.text = gameStatus()
        history.text = if (moveLog.isEmpty()) "No moves yet" else moveLog.takeLast(12).joinToString("   ")
    }

    private fun gameStatus(): String = when {
        engine.isMated -> "Checkmate • ${if (engine.sideToMove == Side.WHITE) "Black" else "White"} wins"
        engine.isStaleMate -> "Draw • Stalemate"
        engine.isKingAttacked -> "${engine.sideToMove} is in check"
        engine.isDraw -> "Draw position"
        else -> "${engine.sideToMove} to move"
    }

    private fun undoMove() {
        if (mode != Mode.LOCAL) { toast("Undo is available in local games only in this build"); return }
        if (moveLog.isNotEmpty()) { engine.undoMove(); moveLog.removeAt(moveLog.lastIndex); selected = null; renderBoard() }
    }

    private fun confirmRestart() {
        AlertDialog.Builder(this).setTitle("Restart game?").setMessage("The current game will be reset.")
            .setNegativeButton("Cancel", null).setPositiveButton("Restart") { _, _ ->
                if (mode == Mode.GUEST) writer?.println("RESTART_REQUEST")
                else if (mode == Mode.HOST && guestConnected) toast("Network restart agreement is not available yet")
                else { resetBoard(); renderBoard() }
            }.show()
    }

    private fun confirmExit() {
        AlertDialog.Builder(this).setTitle("Exit game?").setMessage("Leave the current match?")
            .setNegativeButton("Stay", null).setPositiveButton("Exit") { _, _ -> closeNetwork(); showMenu() }.show()
    }

    private fun resetBoard() { synchronized(engine) { engine.loadFromFen(Board().fen) }; moveLog.clear(); selected = null }
    private fun closeNetwork() { runCatching { writer?.println("QUIT") }; runCatching { socket?.close() }; runCatching { server?.close() }; socket = null; server = null; writer = null; guestConnected = false }
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    override fun onDestroy() { closeNetwork(); executor.shutdownNow(); super.onDestroy() }
}
