"""Exercise production size evaluation/cache with Codec/world adapters, no game launch."""
from pathlib import Path
import re
import subprocess
import tempfile


def main():
    root = Path(__file__).resolve().parents[1]
    production = (root / 'src/main/java/vibe/liteming/gensokyodanmaku/content/entity/danmaku/ProjectileVisualScale.java').read_text(encoding='utf-8')
    production = re.sub(r'(?m)^(?:package|import) .+;\s*', '', production).replace('public final class', 'final class')
    java = r'''
import java.util.*;
@interface SerialClass {} @interface SerialField {}
class CompoundTag {
 Map<String,Object> data=new HashMap<>();void put(String key,Object value){data.put(key,value);}
 boolean contains(String key){return data.containsKey(key);}Object get(String key){return data.get(key);}
}
class NbtOps {static final Object INSTANCE=new Object();}class RandomSource {}
record Result<T>(T value){Optional<T> result(){return Optional.ofNullable(value);}}
interface NumberProvider {
 double value(int age);Codec CODEC=new Codec();
 class Codec {
  Result<Object> encodeStart(Object ops,NumberProvider p){return new Result<>(p);}
  Result<NumberProvider> parse(Object ops,Object tag){return new Result<>(tag instanceof NumberProvider p?p:null);}
 }
}
class EntityNumberProviderEvaluator {static double get(NumberProvider p,int age,double fallback,RandomSource random){return p.value(age);}}
PRODUCTION
public class CheckProjectileVisualScale {
 static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
 static void near(float a,float b){check(Math.abs(a-b)<1e-6,a+" != "+b);}
 static ProjectileVisualScale restored(ProjectileVisualScale original)throws Exception {
  var result=new ProjectileVisualScale();
  for(var name:List.of("base","function")){var f=ProjectileVisualScale.class.getDeclaredField(name);f.setAccessible(true);f.set(result,f.get(original));}
  return result;
 }
 public static void main(String[]args)throws Exception {
  var random=new RandomSource();var value=new ProjectileVisualScale();value.configure(3,null);near(value.current(),3);
  check(!value.update(1,random),"constant size refreshes dimensions every tick");
  var snapshot=restored(value);check(snapshot.update(10,random),"static size not restored after decode");near(snapshot.current(),3);
  value.configure(1,tick->1+tick*.25);value.update(4,random);near(value.current(),2);
  snapshot=restored(value);snapshot.update(8,random);near(snapshot.current(),3);
  check(!snapshot.update(8,random),"unchanged dynamic scale refreshes dimensions");
  value.configure(Float.NaN,null);near(value.current(),1);value.configure(-1,null);near(value.current(),.05f);
  value.configure(1,tick->Double.NaN);value.update(10,random);near(value.current(),1);
  value.configure(1,tick->Double.POSITIVE_INFINITY);value.update(10,random);near(value.current(),1);
  value.configure(1,tick->0);value.update(10,random);near(value.current(),.05f);
  System.out.println("PASS: static and dynamic scale; serialized state reconstruction; age evaluation; refresh epsilon; finite/minimum guards");
 }
}
'''.replace('PRODUCTION', production)
    with tempfile.TemporaryDirectory(prefix='gd-visual-scale-') as folder:
        path = Path(folder) / 'CheckProjectileVisualScale.java'
        path.write_text(java, encoding='utf-8')
        subprocess.run(['javac', '-encoding', 'UTF-8', '-d', folder, str(path)], check=True)
        subprocess.run(['java', '-cp', folder, 'CheckProjectileVisualScale'], check=True)


if __name__ == '__main__':
    main()
