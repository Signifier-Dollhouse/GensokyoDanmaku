"""Exercise real progress renderer geometry with Java adapters, without Minecraft."""
from pathlib import Path
import subprocess
import tempfile

BASE = "vibe/liteming/gensokyodanmaku/"
SOURCES = {
"com/mojang/blaze3d/vertex/PoseStack.java": "package com.mojang.blaze3d.vertex; public class PoseStack {public void pushPose(){} public void popPose(){} public Pose last(){return new Pose();} public static class Pose{public Object pose(){return this;}}}",
"net/neoforged/api/distmarker/Dist.java": "package net.neoforged.api.distmarker; public enum Dist {CLIENT}",
"net/neoforged/api/distmarker/OnlyIn.java": "package net.neoforged.api.distmarker; public @interface OnlyIn {Dist value();}",
"dev/xkmc/l2serial/serialization/marker/SerialClass.java": "package dev.xkmc.l2serial.serialization.marker; public @interface SerialClass {}",
"dev/xkmc/l2serial/serialization/marker/SerialField.java": "package dev.xkmc.l2serial.serialization.marker; public @interface SerialField {}",
"net/minecraft/client/renderer/MultiBufferSource.java": "package net.minecraft.client.renderer; public interface MultiBufferSource {}",
"net/minecraft/resources/ResourceLocation.java": "package net.minecraft.resources; public record ResourceLocation(String id){public static ResourceLocation fromNamespaceAndPath(String a,String b){return new ResourceLocation(a+\":\"+b);}}",
"net/minecraft/world/entity/Entity.java": "package net.minecraft.world.entity; public class Entity {public int tickCount; public int getId(){return 1;}}",
"net/minecraft/world/entity/player/Player.java": "package net.minecraft.world.entity.player; public class Player extends net.minecraft.world.entity.Entity {}",
"net/minecraft/client/Minecraft.java": "package net.minecraft.client; public class Minecraft {private static final Minecraft INSTANCE=new Minecraft(); public net.minecraft.world.entity.player.Player player; public static Minecraft getInstance(){return INSTANCE;}}",
"org/jetbrains/annotations/Nullable.java": "package org.jetbrains.annotations; public @interface Nullable {}",
BASE+"init/GensokyoDanmaku.java": "package vibe.liteming.gensokyodanmaku.init; public class GensokyoDanmaku {public static final String MODID=\"gensokyo_danmaku\";}",
BASE+"content/spell/SpellProgressColor.java": "package vibe.liteming.gensokyodanmaku.content.spell; public class SpellProgressColor {public static int outlineRgb(Object e,int fallback){return fallback;}}",
BASE+"content/spell/spellcircle/SpellRenderState.java": "package vibe.liteming.gensokyodanmaku.content.spell.spellcircle; public class SpellRenderState {public static Object getSpell(Object tex){return tex;}}",
BASE+"content/spell/spellcircle/SpellComponent.java": """package vibe.liteming.gensokyodanmaku.content.spell.spellcircle;
public class SpellComponent {
 public static final java.util.List<Arc> ARCS=new java.util.ArrayList<>();
 public record Arc(float radius,String color,float start,float end){}
 public static final java.util.List<Vertex> VERTICES=new java.util.ArrayList<>();
 public record Vertex(float x,float y,float z,int color){}
 public static class Builder {
  private float x,y,z;
  public Builder addVertex(Object pose,float x,float y,float z){this.x=-x;this.y=y;this.z=-z;return this;}
  public Builder setColor(int r,int g,int b,int a){VERTICES.add(new Vertex(x,y,z,(a<<24)|(r<<16)|(g<<8)|b));return this;}
  public Builder setUv(float u,float v){return this;}
 }
 public static class RenderHandle {
  public float alpha; public final Builder builder=new Builder();
  public final com.mojang.blaze3d.vertex.PoseStack matrix=new com.mojang.blaze3d.vertex.PoseStack();
  public RenderHandle(Object... args){}
 }
 static int parseColor(String color){return (int)Long.parseLong(color.substring(2),16);}
 // The real Stroke class is inserted below by the Python harness.
 STROKE_SOURCE
}""",
BASE+"content/capability/GrazeCapability.java": """package vibe.liteming.gensokyodanmaku.content.capability;
import net.minecraft.world.entity.player.Player;
public class GrazeCapability {
 public static final Holder HOLDER=new Holder();
 public static final java.util.Map<Player,GrazeCapability> CAPS=new java.util.HashMap<>();
 public SpellProgressStatus status=new SpellProgressStatus(0,0,0,0,0,new int[0]);public int received;
 public static class Holder {public GrazeCapability get(Player p){return CAPS.computeIfAbsent(p,k->new GrazeCapability());}}
 public record SpellProgressStatus(int health,int maxHealth,int elapsedTicks,int durationTicks,int completedHealth,int[] healthSegments){public boolean active(){return maxHealth>0||durationTicks>0;}}
 public SpellProgressStatus getPlayerSpellStatus(){return status;}
 public int getPlayerSpellStatusReceivedTick(){return received;}
}""",
BASE+"content/capability/PvpDanmakuStatusOverlay.java": """package vibe.liteming.gensokyodanmaku.content.capability;
public class PvpDanmakuStatusOverlay {
 public static SpellProgress spellProgress(int id){return null;}
 public record SpellProgress(int health,int maxHealth,int elapsedTicks,int durationTicks,int completedHealth,int[] healthSegments,int receivedTick){public boolean active(){return true;}}
}""",
BASE+"content/spell/certification/network/CertificationClientHandler.java": """package vibe.liteming.gensokyodanmaku.content.spell.certification.network;
public class CertificationClientHandler {
 public static ClientTrialState state;
 public static ClientTrialState getState(int id){return state;}
 public static int getReceivedTick(int id){return 100;}
 public record ClientTrialState(int healthLeft,int healthTotal,int segmentMaxHealth,int elapsedTicks,int targetTicks,int completedHealth,int[] healthSegments){public boolean active(){return true;}}
}""",
"CheckProgress.java": """import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import vibe.liteming.gensokyodanmaku.content.spell.spellcircle.*;
import vibe.liteming.gensokyodanmaku.content.capability.GrazeCapability;
import vibe.liteming.gensokyodanmaku.content.spell.certification.network.CertificationClientHandler;
public class CheckProgress {
 static void check(boolean value,String why){if(!value)throw new AssertionError(why);}
 static void draw(Entity e){SpellComponent.ARCS.clear();SpellComponent.VERTICES.clear();SpellProgressCircleRenderer.render(new PoseStack(),null,0,e,0.5f,1);}
 static double amount(String color){return SpellComponent.ARCS.stream().filter(a->a.color().equals(color)).mapToDouble(a->a.end()-a.start()).sum();}
 static float firstX(int color){return SpellComponent.VERTICES.stream().filter(v->v.color()==color).findFirst().orElseThrow().x();}
 static float depth(int color){return SpellComponent.VERTICES.stream().filter(v->v.color()==color).findFirst().orElseThrow().z();}
 // A depth-tested sample at the center of a white HP quad. The colored outline
 // covers the same point and must remain behind the white foreground.
 static int visibleAt(float x,float y){
  float closest=-Float.MAX_VALUE;int visible=0;var vertices=SpellComponent.VERTICES;
  for(int i=0;i<vertices.size();i+=4){
   var a=vertices.get(i);var b=vertices.get(i+1);var c=vertices.get(i+2);var d=vertices.get(i+3);
   if(a.z()<closest)continue;
   if(inside(x,y,a,b,c)||inside(x,y,a,c,d)){closest=a.z();visible=a.color();}
  }
  return visible;
 }
 static boolean inside(float x,float y,SpellComponent.Vertex a,SpellComponent.Vertex b,SpellComponent.Vertex c){
  float u=(b.x()-a.x())*(y-a.y())-(b.y()-a.y())*(x-a.x());
  float v=(c.x()-b.x())*(y-b.y())-(c.y()-b.y())*(x-b.x());
  float w=(a.x()-c.x())*(y-c.y())-(a.y()-c.y())*(x-c.x());
  return (u>=0&&v>=0&&w>=0)||(u<=0&&v<=0&&w<=0);
 }
 public static void main(String[] args){
  var local=new Player();local.tickCount=110;Minecraft.getInstance().player=local;
  var remote=new Player();var cap=GrazeCapability.HOLDER.get(remote);
  cap.status=new GrazeCapability.SpellProgressStatus(75,100,20,100,50,new int[]{50,100});cap.received=100;
  draw(remote);
  check(Math.abs(amount("0xFFFFFFFF")-0.5)<0.0001,"remote segmented HP is not half remaining");
  check(SpellComponent.ARCS.stream().anyMatch(a->a.color().equals("0xFFFFD83D")),"phase boundary absent");
  check(Math.abs(amount("0xFF55D9FF")-0.695)<0.0001,"countdown does not interpolate receipt age");
  check(SpellComponent.ARCS.stream().filter(a->a.color().equals("0xFF55D9FF")).allMatch(a->a.radius()==46),"timer not on legacy inner ring");
  check(firstX(0xFF55D9FF)>0,"timer depletion advances counterclockwise after billboard mirror");
  check(depth(0xFFFFFFFF)>depth(0x55445555),"white HP lies behind background");
  check(depth(0xFFFFD83D)>depth(0xFFFFFFFF),"phase markers lie behind HP");
  var white=SpellComponent.VERTICES.stream().filter(v->v.color()==0xFFFFFFFF).limit(4).toList();
  float sampleX=0,sampleY=0;for(var v:white){sampleX+=v.x()/4;sampleY+=v.y()/4;}
  check(visibleAt(sampleX,sampleY)==0xFFFFFFFF,"depth-tested HP sample is not white");
  check(depth(0xFF55D9FF)>depth(0x55445555),"timer lies behind backgrounds");
  // Fixed quarter/half/three-quarter countdowns: depletion travels top -> right
  // -> bottom -> left in viewer space, never the mirrored inverse.
  for(int elapsed:new int[]{25,50,75}){
   cap.status=new GrazeCapability.SpellProgressStatus(75,100,elapsed,100,50,new int[]{50,100});
   cap.received=0;draw(remote);
   var start=SpellComponent.VERTICES.stream().filter(v->v.color()==0xFF55D9FF).findFirst().orElseThrow();
   if(elapsed==25)check(start.x()>40&&Math.abs(start.y())<0.01,"quarter countdown is not at right");
   if(elapsed==50)check(Math.abs(start.x())<0.01&&start.y()< -40,"half countdown is not at bottom");
   if(elapsed==75)check(start.x()< -40&&Math.abs(start.y())<0.01,"three-quarter countdown is not at left");
  }
  CertificationClientHandler.state=new CertificationClientHandler.ClientTrialState(75,150,100,20,100,50,new int[]{50,100});
  draw(new Entity());
  check(Math.abs(amount("0xFFFFFFFF")-0.5)<0.0001,"certification current HP treated as total HP");
  check(SpellComponent.ARCS.stream().anyMatch(a->a.color().equals("0xFFFFD83D")),"certification phase marker lost");
  CertificationClientHandler.state=null;
  cap.status=new GrazeCapability.SpellProgressStatus(0,0,20,100,0,new int[0]);draw(remote);
  check(amount("0xFFFFFFFF")==0 && amount("0xFF55D9FF")>0,"timer-only spell has fictitious HP");
  cap.status=new GrazeCapability.SpellProgressStatus(0,0,0,0,0,new int[0]);draw(remote);
  check(SpellComponent.ARCS.isEmpty(),"ended spell ring persists");
  System.out.println("PASS: real stroke vertices after Ry(PI), clockwise countdown, visible white HP, frontmost phase markers, state ratios and clear");
 }
}""",
}


def main():
    repo = Path(__file__).resolve().parents[1]
    component = (repo / "src/main/java" / BASE / "content/spell/spellcircle/SpellComponent.java").read_text(encoding="utf-8")
    start = component.index("public static class Stroke {")
    brace = component.index("{", start)
    depth = 1
    end = brace + 1
    while depth:
        depth += (component[end] == "{") - (component[end] == "}")
        end += 1
    stroke = component[start:end]
    # Record arc requests for numeric checks, then execute the real production
    # tessellation and vertex/color output. Builder applies the world Ry(PI).
    stroke = stroke.replace("public void renderProgressRange(", "private void renderVertexRange(")
    wrapper = """public void renderProgressRange(RenderHandle h,float start,float end){
      if(end>start)ARCS.add(new Arc(radius,color,start,end));
      renderVertexRange(h,start,end);
    }"""
    stroke = stroke[:-1] + wrapper + "}"
    key = BASE + "content/spell/spellcircle/SpellComponent.java"
    SOURCES[key] = ("package vibe.liteming.gensokyodanmaku.content.spell.spellcircle;\n"
                    "import net.neoforged.api.distmarker.*;\n"
                    "import dev.xkmc.l2serial.serialization.marker.*;\n"
                    + SOURCES[key].split(";", 1)[1]).replace("STROKE_SOURCE", stroke)
    with tempfile.TemporaryDirectory(prefix="gd-progress-") as directory:
        root = Path(directory)
        files = []
        for name, source in SOURCES.items():
            path = root / name
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(source, encoding="utf-8")
            files.append(str(path))
        files.append(str(repo / "src/main/java" / BASE / "content/spell/spellcircle/SpellProgressCircleRenderer.java"))
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", str(root), *files], check=True)
        subprocess.run(["java", "-cp", str(root), "CheckProgress"], check=True)


if __name__ == "__main__":
    main()
