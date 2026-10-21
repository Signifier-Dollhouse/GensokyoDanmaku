"""Execute production resource getters with attribute/config adapters, not a live game."""
from pathlib import Path
import subprocess
import tempfile
from check_spell_host_routing import method


def main():
    root = Path(__file__).resolve().parents[1]
    base = root / "src/main/java/vibe/liteming/gensokyodanmaku"
    helper = (base / "content/capability/GrazeHelper.java").read_text("utf-8")
    cap = (base / "content/capability/GrazeCapability.java").read_text("utf-8")
    getters = "\n".join(method(helper, signature) for signature in (
        "public static int getMaxResource(", "public static int getMaxPower(",
        "public static double getEffectivePowerLevel(", "public static double getMaximumPowerLevel(",
        "public static float getHitBoxScale(", "public static int getInitialResource(",
        "public static int getInitialPower(", "public static double getGrazeEffectiveness(",
    ))
    attrs = (base / "init/registrate/YHAttributes.java").read_text("utf-8")
    limit = next(line.strip() for line in attrs.splitlines() if "static final double MAX_POWER_BONUS_LIMIT" in line)
    java = """
import java.util.*;
class Entry {String id;Entry(String s){id=s;}String holder(){return id;}}
class YHAttributes {
 __ATTRIBUTE_LIMIT__
 static final Entry MAX_RESOURCE=new Entry("max_resource"),MAX_POWER=new Entry("max_power"),
 INITIAL_RESOURCE=new Entry("initial_resource"),INITIAL_POWER=new Entry("initial_power"),
 GRAZE_EFFECTIVENESS=new Entry("graze"),HITBOX=new Entry("hitbox");
}
class Value {double v;Value(double n){v=n;}double get(){return v;}}
class IntValue {int v;IntValue(int n){v=n;}int get(){return v;}}
class YHModConfig {
 static final YHModConfig COMMON=new YHModConfig();
 final IntValue initialResource=new IntValue(3),danmakuMaxResource=new IntValue(10),
 initialPower=new IntValue(1),danmakuMaxPower=new IntValue(5);
 final Value grazeEffectiveness=new Value(1);
}
class Player {
 final Map<String,Double> attributes=new HashMap<>();
 final GrazeCapability cap=new GrazeCapability();
 Player getAttributes(){return this;}
 boolean hasAttribute(String key){return attributes.containsKey(key);}
 double getAttributeValue(String key){return attributes.get(key);}
 void set(Entry key,double value){attributes.put(key.holder(),value);}
}
class Mth {static double clamp(double v,double min,double max){return Math.max(min,Math.min(max,v));}}
class GrazeCapability {
 static final int MAX_GRAZE=100;
 static final Holder HOLDER=new Holder();
 static class Holder {GrazeCapability get(Player p){return p.cap;}}
 int power;
 POWER_LEVEL
}
class GrazeHelper {GETTERS}
public class CheckGrazeResources {
 static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
 public static void main(String[] args){
  Player p=new Player();
  check(GrazeHelper.getMaxResource(p)==10,"resource cap used initial-resource config");
  check(GrazeHelper.getInitialResource(p)==3,"initial resource changed with cap");
  check(GrazeHelper.getMaxPower(p)==5,"base power cap lost");
  p.set(YHAttributes.MAX_RESOURCE,2);p.set(YHAttributes.INITIAL_RESOURCE,1);
  p.set(YHAttributes.MAX_POWER,3);p.set(YHAttributes.INITIAL_POWER,2);
  check(GrazeHelper.getMaxResource(p)==12,"max resource attribute ignored");
  check(GrazeHelper.getInitialResource(p)==4,"initial resource attribute ignored");
  check(GrazeHelper.getMaxPower(p)==8,"max power attribute ignored");
  check(GrazeHelper.getInitialPower(p)==3,"initial power attribute ignored");
  p.cap.power=125;
  check(GrazeHelper.getEffectivePowerLevel(p)==1.25,"caster_power treated hundredths as levels");
  p.cap.power=950;check(GrazeHelper.getEffectivePowerLevel(p)==8,"caster_power exceeded effective cap");
  p.cap.power=-1;check(GrazeHelper.getEffectivePowerLevel(p)==0,"negative power escaped clamp");
  check(GrazeHelper.getMaximumPowerLevel()==5+YHAttributes.MAX_POWER_BONUS_LIMIT,"analyzer bound diverges from attribute bound");
  p.set(YHAttributes.MAX_POWER,-10);p.cap.power=50;
  check(GrazeHelper.getEffectivePowerLevel(p)==0,"negative effective cap inverted clamp");
  check(GrazeHelper.getHitBoxScale(p)==1,"missing hitbox attribute fallback lost");
  p.set(YHAttributes.HITBOX,.25);check(GrazeHelper.getHitBoxScale(p)==.25,"hitbox attribute ignored");
  p.set(YHAttributes.HITBOX,-1);check(GrazeHelper.getHitBoxScale(p)==0,"negative hitbox scale escaped clamp");
  p.set(YHAttributes.GRAZE_EFFECTIVENESS,2);
  check(GrazeHelper.getGrazeEffectiveness(p)==3,"graze effectiveness additive contract changed");
  System.out.println("PASS: config/attribute resource caps, initial resources, fractional caster_power and hitbox scale");
 }
}
"""
    java = java.replace("__ATTRIBUTE_LIMIT__", limit).replace("POWER_LEVEL", method(cap, "public double getPowerLevel("))
    java = java.replace("GETTERS", getters)
    with tempfile.TemporaryDirectory(prefix="gd-graze-resources-") as directory:
        path = Path(directory) / "CheckGrazeResources.java"
        path.write_text(java, encoding="utf-8")
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", directory, str(path)], check=True)
        subprocess.run(["java", "-cp", directory, "CheckGrazeResources"], check=True)


if __name__ == "__main__":
    main()
