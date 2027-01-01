package hu.csalad.golvaros.net

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import hu.csalad.golvaros.game.EDITION
import hu.csalad.golvaros.game.fromFifteen
import hu.csalad.golvaros.game.Game
import hu.csalad.golvaros.game.Phase
import hu.csalad.golvaros.game.Player
import hu.csalad.golvaros.game.QuestPick
import hu.csalad.golvaros.game.Settings
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.random.Random

data class Room(
    val code: String,
    val host: String,
    val uids: List<String>,
    val rev: Long,
    val game: Game
)

/** A felhasználónak is megmutatható hiba. */
class RoomException(message: String) : Exception(message)

/** Egy szoba egyetlen dokumentum; minden lépés eggyel növeli a sorszámát (rev). */
class Rooms {
    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()
    private val json = Json { ignoreUnknownKeys = true }

    private fun doc(code: String) = db.collection("rooms").document(code)

    suspend fun signIn(): String {
        auth.currentUser?.let { return it.uid }
        val result = auth.signInAnonymously().await()
        return result.user?.uid ?: throw RoomException("Nem sikerült a belépés.")
    }

    suspend fun create(name: String, pawn: Int, color: Int): String {
        val uid = signIn()
        repeat(5) {
            val code = List(6) { ALPHABET[Random.nextInt(ALPHABET.length)] }.joinToString("")
            if (!doc(code).get(Source.SERVER).await().exists()) {
                val game = Game(
                    players = listOf(Player(id = uid, name = name, pawn = pawn, color = color)),
                    settings = Settings(rounds = 45, quest = true, speaker = uid, pick = QuestPick.FIVE),
                    edition = EDITION
                )
                doc(code).set(fields(uid, listOf(uid), 1, game)).await()
                return code
            }
        }
        throw RoomException("Nem sikerült szobát nyitni, próbáld újra.")
    }

    suspend fun join(code: String, name: String, pawn: Int, color: Int) {
        val uid = signIn()
        // Ha ketten egyszerre lépnek be, a lassabb újra próbálja
        repeat(4) {
            val room = parse(doc(code).get(Source.SERVER).await())
                ?: throw RoomException("Nincs ilyen szoba. Ellenőrizd a kódot.")
            if (uid in room.uids) return
            if (room.game.phase != Phase.LOBBY) throw RoomException("Ez a játék már elkezdődött.")
            if (room.game.players.size >= 4) throw RoomException("Ez a szoba megtelt.")
            val game = room.game.copy(
                players = room.game.players + Player(
                    id = uid, name = name, pawn = room.game.freePawn(pawn), color = room.game.freeColor(color)
                )
            )
            if (write(room, game, room.uids + uid)) return
        }
        throw RoomException("Nem sikerült belépni, próbáld újra.")
    }

    /** Hamis, ha közben más telefon már lépett; ilyenkor a friss állapot úgyis megérkezik. */
    suspend fun write(room: Room, game: Game, uids: List<String> = room.uids): Boolean =
        db.runTransaction { transaction ->
            val fresh = transaction.get(doc(room.code))
            if (!fresh.exists() || fresh.getLong("rev") != room.rev) {
                false
            } else {
                transaction.set(doc(room.code), fields(room.host, uids, room.rev + 1, game))
                true
            }
        }.await()

    suspend fun delete(code: String) {
        doc(code).delete().await()
    }

    /** null: a szoba megszűnt. */
    fun listen(code: String): Flow<Room?> = callbackFlow {
        val registration = doc(code).addSnapshotListener { snapshot, error ->
            when {
                error != null -> close(error)
                snapshot == null -> Unit
                snapshot.exists() -> try {
                    parse(snapshot)?.let { trySend(it) }
                } catch (e: RoomException) {
                    close(e)
                }
                // A gyorsítótár üres válasza még nem jelenti, hogy nincs szoba
                !snapshot.metadata.isFromCache -> trySend(null)
            }
        }
        awaitClose { registration.remove() }
    }

    suspend fun beat(code: String, uid: String) {
        doc(code).collection("presence").document(uid)
            .set(mapOf("seen" to FieldValue.serverTimestamp())).await()
    }

    /** Az életjelek: azonosító és a szerver ideje ezredmásodpercben. */
    fun beats(code: String): Flow<List<Pair<String, Long>>> = callbackFlow {
        val registration = doc(code).collection("presence").addSnapshotListener { snapshot, error ->
            if (error != null) close(error)
            else if (snapshot != null) trySend(
                snapshot.documentChanges.mapNotNull { change ->
                    change.document.getTimestamp("seen")?.let { change.document.id to it.toDate().time }
                }
            )
        }
        awaitClose { registration.remove() }
    }

    private fun fields(host: String, uids: List<String>, rev: Long, game: Game): Map<String, Any> = mapOf(
        "host" to host,
        "uids" to uids,
        "phase" to when (game.phase) {
            Phase.LOBBY -> "lobby"
            Phase.OVER -> "end"
            else -> "game"
        },
        "rev" to rev,
        "state" to json.encodeToString(game),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun parse(snapshot: DocumentSnapshot): Room? {
        if (!snapshot.exists()) return null
        return Room(
            code = snapshot.id,
            host = snapshot.getString("host") ?: return null,
            uids = (snapshot.get("uids") as? List<*>)?.filterIsInstance<String>() ?: return null,
            rev = snapshot.getLong("rev") ?: return null,
            game = decode(snapshot.getString("state") ?: return null)
        )
    }

    /** A régebbi verzióval kezdett szobák táblája más, azokat nem lehet folytatni. */
    private fun decode(state: String): Game {
        val game = try {
            json.decodeFromString<Game>(state)
        } catch (_: IllegalArgumentException) {
            null
        }
        // A 15 szintes szobák stadionjai átkerülnek a tíz új szintre
        if (game != null && game.edition in 3..4) return game.copy(edition = EDITION, levels = game.levels.mapValues { fromFifteen(it.value) }, build = null)
        if (game == null || game.edition != EDITION) {
            throw RoomException("Ez a szoba másik verzióval készült. Frissítsen mindenki, és nyissatok új szobát!")
        }
        return game
    }

    private companion object {
        // Összetéveszthető karakterek (0/O, 1/I/L) nélkül
        const val ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"
    }
}
