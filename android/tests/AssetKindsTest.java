import com.postlain.gtavintelligence.AssetKinds;
public class AssetKindsTest {
 static void eq(String x,String y){if(!x.equals(y))throw new AssertionError(x+" != "+y);}
 public static void main(String[] args) {
  eq("texture",AssetKinds.of("x64/veh/paint.YTD"));
  eq("model",AssetKinds.of("stream/x.ydr"));
  eq("audio",AssetKinds.of("audio/foo.awc"));
  eq("animation",AssetKinds.of("cutscene.ycd"));
  eq("world",AssetKinds.of("maps/zone.ymap"));
  eq("archive",AssetKinds.of("nested/dlc.rpf"));
  eq("unknown",AssetKinds.of("script.bin"));
  System.out.println("AssetKindsTest: PASS");
 }
}
