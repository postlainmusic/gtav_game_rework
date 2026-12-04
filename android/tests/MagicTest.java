import com.postlain.gtavintelligence.Magic;
public class MagicTest {
  static void eq(String want,String actual) {
    if(!want.equals(actual)) throw new AssertionError(want+" != "+actual);
  }
  public static void main(String[] args) {
    byte[] open=new byte[]{'7','F','P','R',0,0,0,0,0,0,0,0,'O','P','E','N'};
    byte[] ng=new byte[]{'7','F','P','R',0,0,0,0,0,0,0,0,(byte)255,(byte)255,(byte)239,15};
    eq("rpf7_open",Magic.classify(open,16,"androida.rpf"));
    eq("rpf7_ng",Magic.classify(ng,16,"audio_rel.rpf"));
    eq("rpf_unknown_header",Magic.classify(new byte[]{0,1,2,3},4,"androida.rpf"));
    eq("elf",Magic.classify(new byte[]{0x7f,'E','L','F'},4,"x.so"));
    eq("dex",Magic.classify(new byte[]{'d','e','x','\n'},4,"classes.dex"));
    eq("zip",Magic.classify(new byte[]{'P','K',3,4},4,"x.zip"));
    eq("pe",Magic.classify(new byte[]{'M','Z'},2,"x.exe"));
    eq("unknown",Magic.classify(new byte[]{1},1,"x.bin"));
    eq("37465052",Magic.toHex(open,4));
    System.out.println("MagicTest: PASS");
  }
}
