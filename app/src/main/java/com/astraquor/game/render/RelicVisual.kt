package com.astraquor.game.render

import com.astraquor.game.model.*
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.PerspectiveCamera
import com.badlogic.gdx.graphics.VertexAttributes
import com.badlogic.gdx.graphics.g3d.*
import com.badlogic.gdx.graphics.g3d.attributes.*
import com.badlogic.gdx.graphics.g3d.environment.DirectionalLight
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder
import com.badlogic.gdx.math.Matrix4
import com.badlogic.gdx.math.Quaternion
import com.badlogic.gdx.math.Vector3
import kotlin.math.sin
import kotlin.random.Random

/** Fixed 3x3x3 lattice; each cell deliberately has its own solid mesh instance.
 * Glyph rank is a seeded permutation, independent of frame rate or scan speed. */
internal class RelicVisual {
    private val attrs=(VertexAttributes.Usage.Position or VertexAttributes.Usage.Normal).toLong()
    private val green=Color(.035f,1f,.26f,1f)
    private val red=Color(1f,.035f,.025f,1f)
    private fun lit()=Material(ColorAttribute.createDiffuse(green.cpy()),ColorAttribute.createEmissive(green.cpy()))
    private val lighting=Environment().apply{
        set(ColorAttribute(ColorAttribute.AmbientLight,.46f,.50f,.55f,1f))
        add(DirectionalLight().set(.92f,.96f,1f,-.65f,-.5f,-.7f))
        add(DirectionalLight().set(.48f,.55f,.68f,.7f,.38f,.3f))
    }
    private val metal=Material(ColorAttribute.createDiffuse(Color(.042f,.046f,.055f,1f)),
        ColorAttribute.createSpecular(Color(.92f,.95f,1f,1f)),FloatAttribute.createShininess(48f))
    private fun blockMesh():Model{
        val b=ModelBuilder();b.begin()
        val m=b.part("black polished casing",GL20.GL_TRIANGLES,attrs,metal)
        m.box(0f,0f,0f,.288f,.288f,.288f)
        for(sign in listOf(-1f,1f)){
            m.box(sign*.146f,0f,0f,.012f,.282f,.282f)
            m.box(0f,sign*.146f,0f,.282f,.012f,.282f)
            m.box(0f,0f,sign*.146f,.282f,.282f,.012f)
        }
        return b.end()
    }
    private val block=blockMesh()
    private val lightBox=ModelBuilder().createBox(1f,1f,1f,lit(),attrs)
    private val beaconMesh=ModelBuilder().createSphere(1f,1f,1f,12,8,lit(),attrs)
    private val beamMesh=ModelBuilder().createCylinder(1f,1f,1f,8,lit(),attrs)
    // Original imaginary glyphs, not text from an existing alphabet.
    private val patterns=listOf(
        "0111010001111111010110101","1000101010001000111010001",
        "1111110001011100010011100","1100010100111100010111110",
        "1000101110010100111010001","0010001110101010010011111",
        "1110000100111010010011100","0101011111001001101101010"
    )
    private fun glyphMesh(pattern:String):Model{
        val b=ModelBuilder();b.begin()
        val m=b.part("glyph",GL20.GL_TRIANGLES,attrs,lit())
        pattern.forEachIndexed{i,c->if(c=='1')m.box((i%5-2)*.028f,(2-i/5)*.028f,0f,.025f,.025f,.003f)}
        return b.end()
    }
    private val glyphMeshes=patterns.map(::glyphMesh)
    private data class Cell(val x:Int,val y:Int,val z:Int,val mesh:ModelInstance)
    private data class Glyph(val cell:Cell,val normal:Vector3,val mesh:ModelInstance)
    private val cells=(-1..1).flatMap{x->(-1..1).flatMap{y->(-1..1).map{z->Cell(x,y,z,ModelInstance(block))}}}
    private val normals=listOf(Vector3.X.cpy(),Vector3.X.cpy().scl(-1f),Vector3.Y.cpy(),Vector3.Y.cpy().scl(-1f),Vector3.Z.cpy(),Vector3.Z.cpy().scl(-1f))
    private val glyphs=cells.flatMapIndexed{i,c->normals.mapIndexed{f,n->Glyph(c,n,ModelInstance(glyphMeshes[(i*7+f*3)%glyphMeshes.size]))}}
    private val seams=List(6){ModelInstance(lightBox)}
    private val corners=(-1..1 step 2).flatMap{x->(-1..1 step 2).flatMap{y->(-1..1 step 2).map{z->Vector3(x.toFloat(),y.toFloat(),z.toFloat())}}}
    private val beacons=corners.map{ModelInstance(beaconMesh)}
    private val beams=mutableListOf<ModelInstance>()
    private val base=Matrix4()
    private var lastSite=-1
    private var lastTime=0f
    private var opening=0f
    private var ranks=IntArray(glyphs.size)
    private fun tint(instance:ModelInstance,color:Color,brightness:Float){
        for(m in instance.materials){
            (m.get(ColorAttribute.Diffuse) as? ColorAttribute)?.color?.set(color)?.mul(brightness,brightness,brightness,1f)
            (m.get(ColorAttribute.Emissive) as? ColorAttribute)?.color?.set(color)?.mul(brightness,brightness,brightness,1f)
        }
    }
    fun draw(batch:ModelBatch,camera:PerspectiveCamera,pos:Vector3,radius:Float,inverse:Quaternion?,time:Float,id:Int,state:RelicDecoder.Visual?,pose:FlightMotion.Pose){
        val signal=state?.takeIf{it.systemId==id}
        val decoding=signal?.decoding==true
        val defense=signal?.defense
        val alarm=defense!=null
        val open=decoding||defense?.attacking==true
        if(lastSite!=id){
            lastSite=id;lastTime=time;opening=0f
            val order=glyphs.indices.shuffled(Random(id*739+913))
            order.forEachIndexed{rank,index->ranks[index]=rank}
        }
        val dt=(time-lastTime).coerceIn(0f,.1f);lastTime=time
        opening+=(if(open)1f-opening else -opening)*(dt*2.3f).coerceAtMost(1f)
        if(opening<.001f&&!open)opening=0f
        val step=.309f+.111f*opening
        val edge=step+.153f
        val color=if(alarm)red else green
        val pulse=.78f+.22f*sin(time*(if(alarm)7f else 2.1f)+id)
        base.idt().translate(pos)
        if(inverse!=null)base.rotate(inverse)
        base.rotate(Vector3.Z,-12f+(id%5)*6f).rotate(Vector3.X,19f).rotate(Vector3.Y,time*3f+id*23f)
            .scale(radius,radius,radius)
        batch.begin(camera)
        for(c in cells){
            c.mesh.transform.set(base).translate(c.x*step,c.y*step,c.z*step)
            batch.render(c.mesh,lighting)
        }
        // Six luminous sheets lie in the actual gaps, behind the black blocks.
        if(opening>.02f){
            val width=edge*2f-.06f
            for(axis in 0..2)for(side in 0..1){
                val gap=(if(side==0)-.5f else .5f)*step
                val sheet=seams[axis*2+side]
                sheet.transform.set(base).translate(if(axis==0)gap else 0f,if(axis==1)gap else 0f,if(axis==2)gap else 0f)
                    .scale(if(axis==0).012f else width,if(axis==1).012f else width,if(axis==2).012f else width)
                tint(sheet,color,(opening*.68f+.1f)*pulse);batch.render(sheet)
            }
        }
        val reveal=when{alarm->if(open)glyphs.size else 0;decoding->((signal?.progress?:0f)*glyphs.size).toInt();signal?.recovered==true->glyphs.size;else->0}
        for(i in glyphs.indices){
            if(ranks[i]>=reveal)continue
            val g=glyphs[i];val c=g.cell;val n=g.normal
            // Hidden inner faces are not rendered until the cells spread.
            if(opening<.025f&&c.x*n.x+c.y*n.y+c.z*n.z<.9f)continue
            g.mesh.transform.set(base).translate(c.x*step+n.x*.154f,c.y*step+n.y*.154f,c.z*step+n.z*.154f)
                .rotate(Quaternion().setFromCross(Vector3.Z,n))
            tint(g.mesh,color,pulse);batch.render(g.mesh)
        }
        val origins=ArrayList<Vector3>(8)
        for(i in corners.indices){
            val corner=corners[i].cpy().scl(edge)
            val beacon=beacons[i]
            beacon.transform.set(base).translate(corner).scale(.045f,.045f,.045f)
            tint(beacon,color,pulse);batch.render(beacon)
            origins.add(corner.mul(base))
        }
        // Every emitted laser starts at the actual moving corner beacon.
        if(defense!=null&&defense.beamLife>0f){
            val unit=AltairSystem.METRES_PER_SKY_UNIT
            val unused=origins.indices.toMutableSet()
            defense.beams.forEachIndexed{i,p->
                val target=Vector3(((p.x-pose.x)/unit).toFloat(),((p.y-pose.y)/unit).toFloat(),((p.z-pose.z)/unit).toFloat())
                inverse?.transform(target)
                val candidates=if(unused.isEmpty())origins.indices.toList() else unused.toList()
                val ordered=candidates.sortedBy{origins[it].dst2(target)}
                val pulseIndex=((RelicDefense.LOCK_DURATION-defense.remaining-.45f)/1.5f).toInt().coerceAtLeast(0)
                val nearest=ordered[pulseIndex%minOf(3,ordered.size)]
                unused.remove(nearest)
                val origin=origins[nearest];val delta=target.cpy().sub(origin);val length=delta.len()
                if(length>.001f){
                    while(beams.size<=i)beams.add(ModelInstance(beamMesh))
                    val beam=beams[i]
                    val width=radius*.009f*(.5f+.5f*(defense.beamLife/.42f).coerceIn(0f,1f))
                    beam.transform.idt().translate(origin.cpy().lerp(target,.5f)).rotate(Vector3.Y,delta.nor()).scale(width,length,width)
                    tint(beam,red,1f);batch.render(beam)
                }
            }
        }
        batch.end()
    }
    fun dispose(){block.dispose();lightBox.dispose();beaconMesh.dispose();beamMesh.dispose();glyphMeshes.forEach{it.dispose()}}
}
