package com.modernwarfare.game

import kotlin.math.sqrt

/** Bounded deterministic damage state and lightweight debris simulation. */
internal class DestructionSystem(private val maxDebris: Int = 96) {
    enum class Kind { BUILDING, WINDOW, COVER }
    data class Target(val id: String, val kind: Kind, val x: Float, val y: Float, val z: Float,
        val halfX: Float, val halfY: Float, val halfZ: Float, val maxHealth: Float,
        var health: Float = maxHealth, var destroyed: Boolean = false)
    data class Debris(val x: Float, val y: Float, val z: Float, val vx: Float, val vy: Float,
        val vz: Float, val size: Float, val life: Float)
    private val targets = linkedMapOf<String, Target>()
    private val debris = ArrayList<Debris>()
    private var randomState = 0x13579BDF

    fun register(target: Target) {
        require(target.id.isNotBlank() && target.maxHealth > 0f)
        require(target.halfX > 0f && target.halfY > 0f && target.halfZ > 0f)
        targets[target.id] = target.copy()
    }
    fun isDestroyed(id: String): Boolean = targets[id]?.destroyed ?: false
    fun integrity(id: String): Float = targets[id]?.let { (it.health / it.maxHealth).coerceIn(0f, 1f) } ?: 1f
    fun debrisSnapshot(): List<Debris> = debris.toList()

    fun damage(id: String, amount: Float, impactX: Float, impactY: Float, impactZ: Float): Boolean {
        val target = targets[id] ?: return false
        if (target.destroyed || amount <= 0f) return false
        target.health = (target.health - amount).coerceAtLeast(0f)
        spawnDebris(target, impactX, impactY, impactZ, if (target.health == 0f) 10 else 2)
        if (target.health == 0f) target.destroyed = true
        return true
    }
    fun explosion(x: Float, y: Float, z: Float, radius: Float, damageAmount: Float): Int {
        if (radius <= 0f || damageAmount <= 0f) return 0
        var hit = 0
        targets.values.toList().forEach { t ->
            val dx=t.x-x; val dy=t.y-y; val dz=t.z-z
            val distance=sqrt(dx*dx+dy*dy+dz*dz)
            if (distance < radius && damage(t.id, damageAmount*(1f-distance/radius), x,y,z)) hit++
        }
        return hit
    }
    fun update(deltaSeconds: Float) {
        val dt=deltaSeconds.coerceIn(0f,0.05f)
        for (i in debris.indices.reversed()) {
            val d=debris[i]; val vy=d.vy-9.81f*dt
            val y=(d.y+d.vy*dt).coerceAtLeast(d.size*0.5f); val life=d.life-dt
            if (life<=0f) debris.removeAt(i)
            else debris[i]=d.copy(y=y,vy=if(y<=d.size*0.5f) 0f else vy,life=life)
        }
    }
    private fun spawnDebris(t: Target,x:Float,y:Float,z:Float,count:Int) {
        repeat(count) {
            debris += Debris(x.coerceIn(t.x-t.halfX,t.x+t.halfX),
                y.coerceIn(t.y-t.halfY,t.y+t.halfY).coerceAtLeast(0.15f),
                z.coerceIn(t.z-t.halfZ,t.z+t.halfZ), (nextFloat()*2f-1f)*2.8f,
                1.5f+nextFloat()*3.2f,(nextFloat()*2f-1f)*2.8f,
                0.12f+nextFloat()*0.22f,5.5f)
        }
        while(debris.size>maxDebris) debris.removeAt(0)
    }
    private fun nextFloat():Float {
        randomState=randomState xor (randomState shl 13); randomState=randomState xor (randomState ushr 17)
        randomState=randomState xor (randomState shl 5)
        return (randomState ushr 8).toFloat()/16777215f
    }
    companion object {
        fun forCity():DestructionSystem = DestructionSystem().apply {
            CityLayout.buildings.forEachIndexed { i,b ->
                register(Target("building_"+i,Kind.BUILDING,b.x,b.height*0.5f,b.z,
                    b.width*0.5f,b.height*0.5f,b.depth*0.5f,500f))
                for(floor in 0 until b.floors) for(column in 0 until 3) {
                    register(Target("window_"+i+"_"+floor+"_"+column,Kind.WINDOW,
                        b.x-b.width*0.32f+column*b.width*0.32f,1f+floor*(b.height/b.floors),b.z+b.depth*0.501f,
                        b.width*0.08f,0.36f,0.04f,18f))
                }
            }
        }
    }
}
