package com.osabra.tamagotchi

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.animation.core.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.delay
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.cos
import kotlin.math.PI
import kotlin.random.Random
import io.github.sceneview.SceneView
import io.github.sceneview.math.Position
import io.github.sceneview.math.Rotation
import io.github.sceneview.math.Scale
import io.github.sceneview.math.Size as Size3D
import io.github.sceneview.node.CubeNode
import io.github.sceneview.node.SphereNode
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberMaterialLoader
import io.github.sceneview.rememberRenderer
import io.github.sceneview.rememberView
import com.google.android.filament.View

private data class PetState(
    val hunger: Int = 80, val happiness: Int = 80, val energy: Int = 80, val hygiene: Int = 80,
    val health: Int = 100, val coins: Int = 20, val xp: Int = 0, val level: Int = 1, val food: Int = 2, val toys: Int = 0, val medicine: Int = 0, val games: Int = 0, val wins: Int = 0
)

// Salud: baja si algún stat está crítico (<25) y se recupera si todos están
// bien (>=50). Nunca baja del 10% por descuido: la mascota no muere.
private fun healthAfter(current: Int, hunger: Int, happiness: Int, energy: Int, hygiene: Int, steps: Int): Int {
    val stats = listOf(hunger, happiness, energy, hygiene)
    val critical = stats.count { it < 25 }
    val perStep = when {
        critical >= 2 -> -2
        critical == 1 -> -1
        stats.all { it >= 50 } -> 1
        else -> 0
    }
    val next = current + perStep * steps
    return if (perStep < 0) max(10, next) else next.coerceAtMost(100)
}

private class PetStore(context: Context) {
    private val p = context.getSharedPreferences("pet", Context.MODE_PRIVATE)
    fun load(): PetState {
        val now = System.currentTimeMillis()
        val last = p.getLong("last", now)
        val minutes = ((now - last) / 60_000L).coerceAtMost(24 * 60)
        val hunger = max(0, p.getInt("hunger", 80) - (minutes / 30).toInt())
        val happiness = max(0, p.getInt("happiness", 80) - (minutes / 45).toInt())
        val energy = max(0, p.getInt("energy", 80) - (minutes / 60).toInt())
        val hygiene = max(0, p.getInt("hygiene", 80) - (minutes / 40).toInt())
        // Una hora offline = un paso de salud, igual que el tick en vivo es un minuto.
        val health = healthAfter(p.getInt("health", 100), hunger, happiness, energy, hygiene, (minutes / 60).toInt())
        return PetState(
            hunger, happiness, energy, hygiene,
            health, p.getInt("coins", 20), p.getInt("xp", 0), p.getInt("level", 1), p.getInt("food", 2), p.getInt("toys", 0), p.getInt("medicine", 0), p.getInt("games", 0), p.getInt("wins", 0)
        )
    }
    fun save(s: PetState) = p.edit().putInt("hunger",s.hunger).putInt("happiness",s.happiness).putInt("energy",s.energy).putInt("hygiene",s.hygiene).putInt("health",s.health).putInt("coins",s.coins).putInt("xp",s.xp).putInt("level",s.level).putInt("food",s.food).putInt("toys",s.toys).putInt("medicine",s.medicine).putInt("games",s.games).putInt("wins",s.wins).putLong("last",System.currentTimeMillis()).apply()
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); setContent { TamagotchiApp(PetStore(this)) } }
}

@Composable
private fun TamagotchiApp(store: PetStore) {
    var pet by remember { mutableStateOf(store.load()) }
    var message by remember { mutableStateOf("¡Hola! Soy tu mascota") }
    var shopOpen by remember { mutableStateOf(false) }
    var gameOpen by remember { mutableStateOf(false) }
    var secret by remember { mutableIntStateOf(Random.nextInt(1,4)) }
    fun update(next: PetState, text: String) { var n=next; if(n.xp>=100) n=n.copy(level=n.level+1,xp=n.xp-100); pet=n; store.save(n); message=text }
    LaunchedEffect(Unit) { while(true){ delay(60_000)
        val hunger=max(0,pet.hunger-2); val happiness=max(0,pet.happiness-1); val energy=max(0,pet.energy-1); val hygiene=max(0,pet.hygiene-1)
        val health=healthAfter(pet.health, hunger, happiness, energy, hygiene, 1)
        update(pet.copy(hunger=hunger, happiness=happiness, energy=energy, hygiene=hygiene, health=health), if(health<pet.health) "Me encuentro mal… 🤒" else "Necesito cuidados…")
    } }
    MaterialTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFFFFF7E8)) {
            Column(Modifier.fillMaxSize().padding(horizontal=12.dp, vertical=10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("🐾  Mi Mascota  🐾", fontSize=28.sp, fontWeight=FontWeight.Bold, color=Color(0xFF15131A))
                Text("Nivel " + pet.level + "   🪙 " + pet.coins, fontSize=20.sp, fontWeight=FontWeight.Medium)
                Spacer(Modifier.height(10.dp))
                PetScene(pet.level, pet.health, message.startsWith("Zzz"))
                Text(message, fontSize=18.sp, fontWeight=FontWeight.Bold)
                Text("❤️ Salud " + pet.health + "%", fontSize=15.sp)
                Spacer(Modifier.height(12.dp))
                Stat("🍎 Hambre",pet.hunger)
                Stat("❤️ Felicidad",pet.happiness)
                Stat("⚡ Energía",pet.energy)
                Stat("🛁 Higiene",pet.hygiene)
                Column(horizontalAlignment=Alignment.CenterHorizontally, modifier=Modifier.fillMaxWidth()) { Text("⭐ XP " + pet.xp + "/100", fontSize=18.sp, fontWeight=FontWeight.Medium); Spacer(Modifier.height(4.dp)); Box(Modifier.fillMaxWidth(0.65f).height(12.dp).background(Color(0xFFD6D1D8), RoundedCornerShape(8.dp))) { Box(Modifier.fillMaxWidth((pet.xp.coerceIn(0,100)/100f)).fillMaxHeight().background(Color(0xFFFFC107), RoundedCornerShape(8.dp))) } }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.SpaceEvenly) {
                    Action("🍎","Comer"){
                        if(pet.food>0) update(pet.copy(food=pet.food-1,hunger=(pet.hunger+25).coerceAtMost(100),happiness=(pet.happiness+3).coerceAtMost(100),health=(pet.health+2).coerceAtMost(100),xp=pet.xp+5),"¡Ñam! 😋")
                        else message="No tengo comida..."
                    }
                    Action("🎾","Jugar"){
                        if(pet.energy>=10) update(pet.copy(happiness=(pet.happiness+15).coerceAtMost(100),energy=pet.energy-10,coins=pet.coins+3,xp=pet.xp+10,games=pet.games+1),"¡Qué divertido! 🎉")
                        else message="Estoy cansado..."
                    }
                    Action("🛁","Limpiar"){ update(pet.copy(hygiene=100,happiness=(pet.happiness+5).coerceAtMost(100),health=(pet.health+3).coerceAtMost(100),xp=pet.xp+5),"¡Qué limpio! ✨") }
                    Action("💤","Dormir"){ update(pet.copy(energy=100,health=(pet.health+2).coerceAtMost(100),xp=pet.xp+5),"Zzz... 😴") }
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.Center) {
                    Action("🧸","Juguete"){
                        when {
                            pet.toys<=0 -> message="No tengo juguetes... 🛒"
                            pet.energy<10 -> message="Estoy cansado..."
                            else -> update(pet.copy(toys=pet.toys-1,happiness=(pet.happiness+30).coerceAtMost(100),energy=pet.energy-10,xp=pet.xp+15,games=pet.games+1),"¡Mi juguete favorito! 🧸🎉")
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Action("💊","Medicina"){
                        when {
                            pet.medicine<=0 -> message="No tengo medicina... 🛒"
                            pet.health>=100 -> message="Estoy sano, no la necesito 💪"
                            else -> update(pet.copy(medicine=pet.medicine-1,health=(pet.health+40).coerceAtMost(100),happiness=(pet.happiness+5).coerceAtMost(100),xp=pet.xp+5),"¡Ya me siento mejor! 💊✨")
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.Center) {
                    Button(onClick={shopOpen=true}, modifier=Modifier.width(150.dp).height(52.dp), shape=RoundedCornerShape(28.dp)) { Text("🛒  Tienda", fontSize=17.sp) }
                    Spacer(Modifier.width(12.dp))
                    Button(onClick={secret=Random.nextInt(1,4); gameOpen=true}, modifier=Modifier.width(150.dp).height(52.dp), shape=RoundedCornerShape(28.dp)) { Text("🎮  Juego", fontSize=17.sp) }
                }
                Text("🍎 " + pet.food + "     🎾 " + pet.toys + "     💊 " + pet.medicine, fontSize=17.sp)
                Text("🏆 Partidas " + pet.games + " · Victorias " + pet.wins, fontSize=16.sp)
                if(shopOpen) {
                    AlertDialog(
                        onDismissRequest={shopOpen=false},
                        title={Text("🛒 Tienda · " + pet.coins + " 🪙")},
                        text={
                            Column(verticalArrangement=Arrangement.spacedBy(6.dp)) {
                                Button(onClick={if(pet.coins>=10) update(pet.copy(coins=pet.coins-10,food=pet.food+3),"¡+3 comidas! 🍎") else message="Necesito más monedas"}) { Text("🍎 3 comidas · 10 🪙") }
                                Button(onClick={if(pet.coins>=25) update(pet.copy(coins=pet.coins-25,toys=pet.toys+1),"¡Nuevo juguete! 🎾") else message="Necesito 25 monedas"}) { Text("🎾 Juguete · 25 🪙") }
                                Button(onClick={if(pet.coins>=30) update(pet.copy(coins=pet.coins-30,medicine=pet.medicine+1),"¡Medicina guardada! 💊") else message="Necesito 30 monedas"}) { Text("💊 Medicina · 30 🪙") }
                            }
                        },
                        confirmButton={TextButton(onClick={shopOpen=false}){Text("Cerrar")}}
                    )
                }
                if(gameOpen) {
                    val secret=remember { Random.nextInt(1,4) }
                    AlertDialog(
                        onDismissRequest={gameOpen=false},
                        title={Text("🎮 Adivina el número")},
                        text={
                            Column(horizontalAlignment=Alignment.CenterHorizontally) {
                                Text("Elige 1, 2 o 3. Si aciertas ganas 12 monedas.")
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                                    Button(onClick={gameOpen=false; if(secret==1) update(pet.copy(coins=pet.coins+12,happiness=(pet.happiness+10).coerceAtMost(100),xp=pet.xp+15,wins=pet.wins+1,games=pet.games+1),"¡Has ganado! 🏆") else update(pet.copy(games=pet.games+1),"¡Casi! 😄")}){Text("1")}
                                    Button(onClick={gameOpen=false; if(secret==2) update(pet.copy(coins=pet.coins+12,happiness=(pet.happiness+10).coerceAtMost(100),xp=pet.xp+15,wins=pet.wins+1,games=pet.games+1),"¡Has ganado! 🏆") else update(pet.copy(games=pet.games+1),"¡Casi! 😄")}){Text("2")}
                                    Button(onClick={gameOpen=false; if(secret==3) update(pet.copy(coins=pet.coins+12,happiness=(pet.happiness+10).coerceAtMost(100),xp=pet.xp+15,wins=pet.wins+1,games=pet.games+1),"¡Has ganado! 🏆") else update(pet.copy(games=pet.games+1),"¡Casi! 😄")}){Text("3")}
                                }
                            }
                        },
                        confirmButton={TextButton(onClick={gameOpen=false}){Text("Salir")}}
                    )
                }
            }
        }
    }
}

@Composable
private fun PetScene2D(level: Int, health: Int, sleeping: Boolean) {
    val stage = when {
        level < 3 -> 0
        level < 6 -> 1
        level < 10 -> 2
        level < 15 -> 3
        else -> 4
    }

    // Respiración/balanceo suave de la mascota.
    val transition = rememberInfiniteTransition(label = "pet")
    val breath by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breath"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(300.dp)
            .clip(RoundedCornerShape(30.dp))
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val sky = when (stage) {
                0 -> Brush.verticalGradient(listOf(Color(0xFFFFDDA9), Color(0xFFE99A6D)))
                1 -> Brush.verticalGradient(listOf(Color(0xFF72D1FF), Color(0xFF68B96D)))
                2 -> Brush.verticalGradient(listOf(Color(0xFFFFC88F), Color(0xFFB96A4F)))
                3 -> Brush.verticalGradient(listOf(Color(0xFF61C27D), Color(0xFF1F6047)))
                else -> Brush.verticalGradient(listOf(Color(0xFF7865D0), Color(0xFF1C336B)))
            }
            drawRect(sky)

            when (stage) {
                0 -> {
                    drawCircle(Color(0xFFFFF0BE), h * 0.16f, Offset(w * 0.79f, h * 0.17f))
                    drawCircle(Color(0xFFFFB47D), h * 0.035f, Offset(w * 0.15f, h * 0.20f))
                    drawCircle(Color(0xFFFFB47D), h * 0.025f, Offset(w * 0.25f, h * 0.28f))
                    drawRect(Color(0xFF8F5B46), Offset(0f, h * 0.77f), Size(w, h * 0.23f))
                    for (i in 0..4) {
                        val x = w * (0.06f + i * 0.23f)
                        drawCircle(Color(0xFFB56E50), h * 0.12f, Offset(x, h * 0.72f))
                        drawCircle(Color(0xFFCA805C), h * 0.08f, Offset(x - h * 0.02f, h * 0.68f))
                    }
                }
                1 -> {
                    drawCircle(Color(0x99FFF7C2), h * 0.20f, Offset(w * 0.15f, h * 0.18f))
                    drawCircle(Color(0xFFFFE36B), h * 0.028f, Offset(w * 0.15f, h * 0.17f))
                    drawRect(Color(0xFF5FA94F), Offset(0f, h * 0.75f), Size(w, h * 0.25f))
                    for (i in 0..5) {
                        val x = w * (0.06f + i * 0.19f)
                        drawRect(Color(0xFF765034), Offset(x, h * 0.62f), Size(w * 0.028f, h * 0.18f))
                        drawCircle(Color(0xFF276B4D), h * 0.115f, Offset(x, h * 0.64f))
                        drawCircle(Color(0xFF3D8E55), h * 0.10f, Offset(x + w * 0.055f, h * 0.60f))
                        drawCircle(Color(0xFF58AA5E), h * 0.07f, Offset(x + w * 0.03f, h * 0.54f))
                    }
                }
                2 -> {
                    drawCircle(Color(0xFFFFF0C0), h * 0.12f, Offset(w * 0.79f, h * 0.16f))
                    drawCircle(Color(0xFFFFB17A), h * 0.035f, Offset(w * 0.15f, h * 0.20f))
                    drawRect(Color(0xFF7D4F3D), Offset(0f, h * 0.77f), Size(w, h * 0.23f))
                    for (i in 0..3) {
                        val x = w * (0.07f + i * 0.29f)
                        drawCircle(Color(0xFF8F5441), h * 0.12f, Offset(x, h * 0.72f))
                        drawCircle(Color(0xFFAA654B), h * 0.08f, Offset(x - h * 0.02f, h * 0.68f))
                    }
                }
                3 -> {
                    drawCircle(Color(0x88E5FFCF), h * 0.17f, Offset(w * 0.14f, h * 0.18f))
                    drawCircle(Color(0xFF7ED59A), h * 0.10f, Offset(w * 0.25f, h * 0.23f))
                    drawRect(Color(0xFF23573D), Offset(0f, h * 0.77f), Size(w, h * 0.23f))
                    for (i in 0..4) {
                        val x = w * (0.03f + i * 0.24f)
                        drawCircle(Color(0xFF153D31), h * 0.125f, Offset(x, h * 0.69f))
                        drawCircle(Color(0xFF2D7650), h * 0.10f, Offset(x + w * 0.06f, h * 0.64f))
                        drawRect(Color(0xFF69452C), Offset(x + w * 0.035f, h * 0.65f), Size(w * 0.025f, h * 0.18f))
                    }
                }
                else -> {
                    drawCircle(Color(0xFFFFF7C6), h * 0.11f, Offset(w * 0.80f, h * 0.17f))
                    drawCircle(Color(0xFF7560C8), h * 0.09f, Offset(w * 0.76f, h * 0.15f))
                    for (p in listOf(0.07f to 0.13f, 0.23f to 0.24f, 0.40f to 0.12f, 0.61f to 0.26f, 0.89f to 0.12f)) {
                        drawCircle(Color(0xFFFFE9A8), h * 0.012f, Offset(w * p.first, h * p.second))
                    }
                    drawRect(Color(0xFF1B315E), Offset(0f, h * 0.77f), Size(w, h * 0.23f))
                    for (i in 0..5) {
                        drawCircle(Color(0xFF122A4A), h * 0.10f, Offset(w * (0.02f + i * 0.20f), h * 0.73f))
                    }
                }
            }

            // Mascota Muse dibujada en 2D: peluche redondeado color crema,
            // cara lisa crema, ojos negros redondos, sonrisa pequeña y
            // mejillas rosadas. Sustituye a la escena 3D (SceneView/GLB),
            // que en el móvil se veía como un rectángulo gris sin animal.
            // Crece un poco con la etapa y respira/balancea suavemente.
            val grow = 0.80f + stage * 0.05f
            val petH = h * 0.86f * grow
            val petW = petH * 0.84f
            val cx = w / 2f
            val groundY = h * 0.94f
            val bob = (breath - 0.5f) * h * 0.012f
            val topY = groundY - petH + bob

            // Sombra en el suelo.
            drawOval(
                color = Color(0x33000000),
                topLeft = Offset(cx - petW * 0.38f, groundY - petH * 0.035f),
                size = Size(petW * 0.76f, petH * 0.07f)
            )

            rotate(degrees = (breath - 0.5f) * 1.6f, pivot = Offset(cx, groundY)) {
                val fur = Brush.verticalGradient(
                    listOf(Color(0xFFF3E7D3), Color(0xFFE7D3B8), Color(0xFFDEC39E)),
                    startY = topY, endY = groundY
                )
                val furDark = Color(0xFFD9BE97)

                // Brazos: cápsulas inclinadas a los lados del cuerpo.
                for (side in listOf(-1f, 1f)) {
                    rotate(degrees = side * 14f, pivot = Offset(cx + side * petW * 0.40f, topY + petH * 0.48f)) {
                        drawRoundRect(
                            brush = fur,
                            topLeft = Offset(cx + side * petW * 0.40f - petW * 0.085f, topY + petH * 0.44f),
                            size = Size(petW * 0.17f, petH * 0.42f),
                            cornerRadius = CornerRadius(petW * 0.085f, petW * 0.085f)
                        )
                    }
                }
                // Pies.
                for (side in listOf(-1f, 1f)) {
                    drawRoundRect(
                        brush = fur,
                        topLeft = Offset(cx + side * petW * 0.20f - petW * 0.13f, groundY - petH * 0.10f + bob),
                        size = Size(petW * 0.26f, petH * 0.10f),
                        cornerRadius = CornerRadius(petW * 0.07f, petW * 0.07f)
                    )
                }
                // Cuerpo redondeado (una sola forma de peluche).
                val body = Path().apply {
                    moveTo(cx, topY)
                    cubicTo(cx + petW * 0.34f, topY, cx + petW * 0.46f, topY + petH * 0.18f, cx + petW * 0.47f, topY + petH * 0.45f)
                    cubicTo(cx + petW * 0.48f, topY + petH * 0.72f, cx + petW * 0.42f, groundY + bob - petH * 0.06f, cx + petW * 0.24f, groundY + bob - petH * 0.045f)
                    lineTo(cx - petW * 0.24f, groundY + bob - petH * 0.045f)
                    cubicTo(cx - petW * 0.42f, groundY + bob - petH * 0.06f, cx - petW * 0.48f, topY + petH * 0.72f, cx - petW * 0.47f, topY + petH * 0.45f)
                    cubicTo(cx - petW * 0.46f, topY + petH * 0.18f, cx - petW * 0.34f, topY, cx, topY)
                    close()
                }
                drawPath(body, brush = fur)
                // Textura de pelo: trazos cortos deterministas dentro del cuerpo.
                clipPath(body) {
                    val rnd = Random(42)
                    repeat(260) {
                        val x = cx + (rnd.nextFloat() - 0.5f) * petW * 0.92f
                        val y = topY + rnd.nextFloat() * petH
                        val len = petH * (0.012f + rnd.nextFloat() * 0.02f)
                        drawLine(
                            color = if (rnd.nextBoolean()) Color(0x2ED9BE97) else Color(0x2EFFF6E6),
                            start = Offset(x, y),
                            end = Offset(x + (rnd.nextFloat() - 0.5f) * len, y + len),
                            strokeWidth = petW * 0.006f,
                            cap = StrokeCap.Round
                        )
                    }
                    // Sombra suave en los laterales para dar volumen.
                    drawRect(
                        brush = Brush.horizontalGradient(
                            listOf(Color(0x1F8A6D45), Color(0x00000000), Color(0x00000000), Color(0x1F8A6D45)),
                            startX = cx - petW * 0.5f, endX = cx + petW * 0.5f
                        ),
                        topLeft = Offset(cx - petW * 0.5f, topY),
                        size = Size(petW, petH)
                    )
                }
                drawPath(body, color = furDark, style = Stroke(width = petW * 0.008f))

                // Cara lisa crema.
                val faceW = petW * 0.68f
                val faceH = petH * 0.34f
                val faceTop = topY + petH * 0.075f
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFFFFF3DC), Color(0xFFFBE8C8)),
                        startY = faceTop, endY = faceTop + faceH
                    ),
                    topLeft = Offset(cx - faceW / 2f, faceTop),
                    size = Size(faceW, faceH),
                    cornerRadius = CornerRadius(faceW * 0.42f, faceH * 0.48f)
                )
                // Mejillas rosadas.
                for (side in listOf(-1f, 1f)) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(Color(0x66F5A08C), Color(0x00F5A08C)),
                            center = Offset(cx + side * faceW * 0.31f, faceTop + faceH * 0.62f),
                            radius = faceW * 0.16f
                        ),
                        radius = faceW * 0.16f,
                        center = Offset(cx + side * faceW * 0.31f, faceTop + faceH * 0.62f)
                    )
                }
                // Ojos negros redondos con brillo (cerrados si duerme).
                val eyeY = faceTop + faceH * 0.46f
                for (side in listOf(-1f, 1f)) {
                    val ex = cx + side * faceW * 0.21f
                    if (sleeping) {
                        drawArc(
                            color = Color(0xFF2B2118),
                            startAngle = 15f, sweepAngle = 150f, useCenter = false,
                            topLeft = Offset(ex - faceW * 0.055f, eyeY - faceW * 0.045f),
                            size = Size(faceW * 0.11f, faceW * 0.09f),
                            style = Stroke(width = faceW * 0.016f, cap = StrokeCap.Round)
                        )
                    } else {
                        drawCircle(Color(0xFF17120E), faceW * 0.052f, Offset(ex, eyeY))
                        drawCircle(Color.White, faceW * 0.017f, Offset(ex - faceW * 0.017f, eyeY - faceW * 0.019f))
                    }
                }
                // Sonrisa pequeña curvada (o boquita dormida).
                if (sleeping) {
                    drawCircle(Color(0xFF2B2118), faceW * 0.018f, Offset(cx, faceTop + faceH * 0.68f), style = Stroke(width = faceW * 0.013f))
                } else {
                    drawArc(
                        color = Color(0xFF2B2118),
                        startAngle = 25f, sweepAngle = 130f, useCenter = false,
                        topLeft = Offset(cx - faceW * 0.085f, faceTop + faceH * 0.50f),
                        size = Size(faceW * 0.17f, faceW * 0.13f),
                        style = Stroke(width = faceW * 0.016f, cap = StrokeCap.Round)
                    )
                }
            }
        }

    }
}

// Escena de la mascota: Muse en 3D (primitivas SceneView) sobre el dibujo
// 2D anterior, que queda como fallback con el botón 3D/2D de la esquina.
@Composable
private fun PetScene(level: Int, health: Int, sleeping: Boolean) {
    val stage = when {
        level < 3 -> 0
        level < 6 -> 1
        level < 10 -> 2
        level < 15 -> 3
        else -> 4
    }
    var use3d by remember { mutableStateOf(true) }
    val transition = rememberInfiniteTransition(label = "pet3d")
    val breath by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breath3d"
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(300.dp)
            .clip(RoundedCornerShape(30.dp))
    ) {
        PetScene2D(level, health, sleeping)
        if (use3d) {
            Muse3D(stage, sleeping, breath)
        }
        if (sleeping) {
            Text(
                "Z z z",
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF4A3B2A),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 36.dp, top = 18.dp)
                    .graphicsLayer { alpha = 0.45f + breath * 0.55f; translationY = -breath * 10f }
            )
        }
        Text(
            if (use3d) "3D" else "2D",
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF4A3B2A),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp)
                .background(Color(0xCCFFF7E8), RoundedCornerShape(14.dp))
                .clickable { use3d = !use3d }
                .padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

// Muse en 3D compuesta con primitivas (esferas escaladas) en código:
// cuerpo elipsoide crema, placa de cara aplanada, ojos negros con brillo,
// mejillas rosadas, sonrisa de esferitas, brazos y pies. Superficie opaca
// con el color de cielo de la etapa y escenario 3D integrado (suelo,
// colinas, árboles, sol/luna), sin depender de la transparencia que en el
// Xiaomi se veía como un rectángulo gris.
@Composable
private fun Muse3D(stage: Int, sleeping: Boolean, breath: Float) {
    val engine = rememberEngine()
    val materialLoader = rememberMaterialLoader(engine)
    val sky = when (stage) {
        0 -> Color(0xFFFFDDA9)
        1 -> Color(0xFF72D1FF)
        2 -> Color(0xFFFFC88F)
        3 -> Color(0xFF61C27D)
        else -> Color(0xFF7865D0)
    }
    val renderer = rememberRenderer(engine).apply {
        clearOptions.clear = true
        clearOptions.clearColor = floatArrayOf(sky.red, sky.green, sky.blue, 1f)
    }
    val view = rememberView(engine).apply {
        blendMode = View.BlendMode.OPAQUE
    }
    val fur = remember(materialLoader) {
        materialLoader.createColorInstance(Color(0xFFF0E0C6), metallic = 0f, roughness = 0.95f)
    }
    val faceMat = remember(materialLoader) {
        materialLoader.createColorInstance(Color(0xFFFFF1D8), metallic = 0f, roughness = 0.85f)
    }
    val darkMat = remember(materialLoader) {
        materialLoader.createColorInstance(Color(0xFF17120E), metallic = 0f, roughness = 0.35f)
    }
    val whiteMat = remember(materialLoader) {
        materialLoader.createColorInstance(Color.White, metallic = 0f, roughness = 0.4f)
    }
    val cheekMat = remember(materialLoader) {
        materialLoader.createColorInstance(Color(0xFFF2A18E), metallic = 0f, roughness = 0.9f)
    }
    val groundMat = remember(materialLoader, stage) {
        materialLoader.createColorInstance(
            when (stage) {
                0 -> Color(0xFF8F5B46); 1 -> Color(0xFF5FA94F); 2 -> Color(0xFF7D4F3D)
                3 -> Color(0xFF23573D); else -> Color(0xFF1B315E)
            }, metallic = 0f, roughness = 1f
        )
    }
    val hillMat = remember(materialLoader, stage) {
        materialLoader.createColorInstance(
            when (stage) {
                0 -> Color(0xFFB56E50); 1 -> Color(0xFF3D8E55); 2 -> Color(0xFF8F5441)
                3 -> Color(0xFF2D7650); else -> Color(0xFF122A4A)
            }, metallic = 0f, roughness = 1f
        )
    }
    val trunkMat = remember(materialLoader) {
        materialLoader.createColorInstance(Color(0xFF765034), metallic = 0f, roughness = 1f)
    }
    val sunMat = remember(materialLoader, stage) {
        materialLoader.createColorInstance(
            if (stage == 4) Color(0xFFFFF7C6) else Color(0xFFFFF0BE),
            metallic = 0f, roughness = 0.6f
        )
    }

    // Zoom global de la escena: con la cámara por defecto Muse salía en
    // primerísimo plano (solo la panza). Al escalar mascota y escenario
    // por 0,42 se ve entera y centrada, con margen y escenario alrededor,
    // también en la etapa máxima (s crece con el nivel).
    val zoom = 0.42f
    val s = (0.80f + stage * 0.05f) * zoom
    val bob = (breath - 0.5f) * 0.045f * zoom
    fun pos(x: Float, y: Float, z: Float) = Position(x * s, y * s + bob, z * s)

    SceneView(
        modifier = Modifier.fillMaxSize(),
        isOpaque = true,
        engine = engine,
        renderer = renderer,
        view = view,
        cameraManipulator = null
    ) {
        // Escenario: suelo, colinas, árboles y sol/luna.
        CubeNode(
            size = Size3D(x = 14f, y = 0.1f * zoom, z = 9f),
            materialInstance = groundMat,
            position = Position(0f, -0.98f * zoom, -1f)
        )
        for (side in listOf(-1f, 1f)) {
            SphereNode(
                radius = 0.55f * zoom, stacks = 24, slices = 24,
                materialInstance = hillMat,
                position = Position(side * 1.55f * zoom, -0.88f * zoom, -1.7f * zoom),
                scale = Scale(2.3f, 0.62f, 0.7f)
            )
            SphereNode(
                radius = 0.07f * zoom, stacks = 12, slices = 12,
                materialInstance = trunkMat,
                position = Position(side * 1.5f * zoom, -0.72f * zoom, -1.05f * zoom),
                scale = Scale(0.8f, 2.6f, 0.8f)
            )
            SphereNode(
                radius = 0.30f * zoom, stacks = 24, slices = 24,
                materialInstance = hillMat,
                position = Position(side * 1.5f * zoom, -0.32f * zoom, -1.05f * zoom),
                scale = Scale(1f, 1.25f, 1f)
            )
        }
        SphereNode(
            radius = 0.19f * zoom, stacks = 24, slices = 24,
            materialInstance = sunMat,
            position = Position(1.38f * zoom, 0.88f * zoom, -2f * zoom)
        )
        if (stage == 4) {
            for (p in listOf(-1.5f to 0.95f, -0.9f to 0.65f, 0.2f to 1.05f, 0.85f to 0.6f, -1.75f to 0.4f)) {
                SphereNode(
                    radius = 0.022f * zoom, stacks = 8, slices = 8,
                    materialInstance = sunMat,
                    position = Position(p.first * zoom, p.second * zoom, -2f * zoom)
                )
            }
        }

        // Brazos (elipsoides inclinados, se balancean al respirar).
        for (side in listOf(-1f, 1f)) {
            SphereNode(
                radius = 0.16f * s, stacks = 28, slices = 28,
                materialInstance = fur,
                position = pos(side * 0.63f, -0.10f, 0f),
                rotation = Rotation(z = side * (13f + breath * 6f)),
                scale = Scale(0.95f, 2.35f, 0.95f)
            )
        }
        // Pies.
        for (side in listOf(-1f, 1f)) {
            SphereNode(
                radius = 0.17f * s, stacks = 24, slices = 24,
                materialInstance = fur,
                position = pos(side * 0.27f, -0.84f, 0.07f),
                scale = Scale(1.15f, 0.55f, 1.3f)
            )
        }
        // Cuerpo: elipsoide crema.
        SphereNode(
            radius = 0.62f * s, stacks = 48, slices = 48,
            materialInstance = fur,
            position = pos(0f, 0.05f, 0f),
            scale = Scale(1.05f, 1.25f + breath * 0.02f, 0.82f)
        )
        // Placa de cara aplanada.
        SphereNode(
            radius = 0.46f * s, stacks = 48, slices = 48,
            materialInstance = faceMat,
            position = pos(0f, 0.38f, 0.30f),
            scale = Scale(1.15f, 0.78f, 0.45f)
        )
        // Mejillas rosadas.
        for (side in listOf(-1f, 1f)) {
            SphereNode(
                radius = 0.09f * s, stacks = 20, slices = 20,
                materialInstance = cheekMat,
                position = pos(side * 0.33f, 0.29f, 0.45f),
                scale = Scale(1f, 0.72f, 0.28f)
            )
        }
        // Ojos negros con brillo (aplanados si duerme).
        for (side in listOf(-1f, 1f)) {
            if (sleeping) {
                SphereNode(
                    radius = 0.055f * s, stacks = 16, slices = 16,
                    materialInstance = darkMat,
                    position = pos(side * 0.21f, 0.42f, 0.50f),
                    scale = Scale(1.7f, 0.28f, 0.4f)
                )
            } else {
                SphereNode(
                    radius = 0.056f * s, stacks = 24, slices = 24,
                    materialInstance = darkMat,
                    position = pos(side * 0.21f, 0.42f, 0.50f),
                    scale = Scale(1f, 1f, 0.55f)
                )
                SphereNode(
                    radius = 0.018f * s, stacks = 12, slices = 12,
                    materialInstance = whiteMat,
                    position = pos(side * 0.21f - 0.018f, 0.445f, 0.535f)
                )
            }
        }
        // Sonrisa: arco de esferitas (boquita pequeña si duerme).
        if (sleeping) {
            SphereNode(
                radius = 0.022f * s, stacks = 12, slices = 12,
                materialInstance = darkMat,
                position = pos(0f, 0.30f, 0.515f),
                scale = Scale(1f, 1f, 0.4f)
            )
        } else {
            for (i in 0..6) {
                val angle = PI * (1.12 + i * 0.127)
                SphereNode(
                    radius = 0.0135f * s, stacks = 10, slices = 10,
                    materialInstance = darkMat,
                    position = pos(
                        (cos(angle) * 0.078).toFloat(),
                        0.375f + (sin(angle) * 0.062).toFloat(),
                        0.515f
                    )
                )
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: Int) {
    Column(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(label, fontSize = 17.sp)
            Text("$value%", fontSize = 17.sp)
        }
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth().height(13.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            repeat(10) { i ->
                Box(Modifier.weight(1f).fillMaxHeight().background(if (i < value / 10) Color(0xFF48C96B) else Color(0xFFE1DDD8), RoundedCornerShape(2.dp)))
            }
        }
    }
}
@Composable
private fun Action(icon:String,text:String,onClick:()->Unit) {
    Button(onClick=onClick, Modifier.width(82.dp).height(104.dp), shape=RoundedCornerShape(20.dp), contentPadding=PaddingValues(4.dp)) {
        Column(horizontalAlignment=Alignment.CenterHorizontally, verticalArrangement=Arrangement.Center) {
            Text(icon, fontSize=30.sp)
            Spacer(Modifier.height(5.dp))
            Text(text, fontSize=13.sp)
        }
    }
}
