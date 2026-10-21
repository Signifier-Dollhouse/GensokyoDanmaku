"""Compare production compact vertices with the original matrix path using real JOML."""
from pathlib import Path
import os, subprocess, tempfile, sys
sys.dont_write_bytecode = True
from check_player_clone_lifecycle import method
root = Path(__file__).resolve().parents[1]
s = (root / 'src/main/java/vibe/liteming/gensokyodanmaku/client/render/danmaku/BillboardProjectileBatch.java').read_text(encoding='utf-8')
instance = method(s, 'private Instance instance(')
record = s[s.index('public record Instance('):s.rfind('}')]
jar = next(p for p in (Path.home()/'.gradle/caches/modules-2/files-2.1/org.joml/joml/1.10.5').rglob('joml-1.10.5.jar'))
java = r"""
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import java.util.Random;
class PoseStack {Matrix4f matrix;PoseStack(Matrix4f m){matrix=m;}PoseStack last(){return this;}Matrix4f pose(){return matrix;}}
class SimplifiedProjectile {int tickCount;}
class BulkDataWriter {void addVertex(float x,float y,float z,float u,float v,int color){}}
public class CheckBillboard {
 double rotation;CheckBillboard(double r){rotation=r;}
 INSTANCE
 RECORD
 public static void main(String[]args){
  Random random=new Random(128344);
  for(double rotation:new double[]{0,20,40,80})for(int i=0;i<1000;i++){
   Quaternionf camera=new Quaternionf().rotationXYZ(random.nextFloat()*6,random.nextFloat()*6,random.nextFloat()*6);
   Matrix4f view=new Matrix4f().translation(random.nextFloat()*10,random.nextFloat()*10,random.nextFloat()*10)
    .rotateXYZ(random.nextFloat()*6,random.nextFloat()*6,random.nextFloat()*6)
    .scale(.1f+random.nextFloat()*3,.1f+random.nextFloat()*3,.1f+random.nextFloat()*3);
   var e=new SimplifiedProjectile();e.tickCount=random.nextInt(10000);
   float partial=random.nextFloat(),scale=.05f+random.nextFloat()*8;
   float x=random.nextFloat()*100,y=random.nextFloat()*100,z=random.nextFloat()*100;
   var actual=new CheckBillboard(rotation).instance(e,camera,new PoseStack(view),x,y,z,partial,0xffaabbcc,scale);
   Matrix4f reference=new Matrix4f(view).translate(x,y,z).scale(scale).rotate(camera);
   if(rotation!=0)reference.rotate(new Quaternionf().rotationAxis((e.tickCount+partial)*360f/(float)rotation*((float)java.lang.Math.PI/180f),0,0,1));
   for(float a:new float[]{-.5f,.5f})for(float b:new float[]{-.5f,.5f}){
    Vector3f wanted=reference.transformPosition(new Vector3f(a,b,0));
    Vector3f got=new Vector3f(actual.x+actual.rx*a+actual.ux*b,actual.y+actual.ry*a+actual.uy*b,actual.z+actual.rz*a+actual.uz*b);
    if(got.distance(wanted)>0.001f)throw new AssertionError(got+" != "+wanted+" rotation="+rotation);
   }
  }
  System.out.println("PASS: 16000 compact vertices match matrix rendering; rotated/nonuniform views, size and age rotation");
 }
}
""".replace('INSTANCE',instance).replace('RECORD',record)
with tempfile.TemporaryDirectory(prefix='gd-billboard-') as folder:
 path=Path(folder)/'CheckBillboard.java';path.write_text(java,encoding='utf-8')
 subprocess.run(['javac','-encoding','UTF-8','-cp',str(jar),'-d',folder,str(path)],check=True)
 subprocess.run(['java','-cp',folder+os.pathsep+str(jar),'CheckBillboard'],check=True)
