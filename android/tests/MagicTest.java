import com.postlain.gtavintelligence.Magic;
public class MagicTest {
  static void eq(String want,String actual) {
    if(!want.equals(actual)) throw new AssertionError(want+" != "+actual);
  }
  public static void main(String[] args) {
    eq("rpf_signature",Magic.classify(new byte[]{'R','P','F','7'},4,"androida.rpf"));
    eq("rpf_unknown_header",Magic.classify(new byte[]{0,1,2,3},4,"androida.rpf"));
    eq("elf",Magic.classify(new byte[]{0x7f,'E','L','F'},4,"x.so"));
    eq("dex",Magic.classify(new byte[]{'d','e','x','\n'},4,"classes.dex"));
    eq("zip",Magic.classify(new byte[]{'P','K',3,4},4,"x.zip"));
    eq("pe",Magic.classify(new byte[]{'M','Z'},2,"x.exe"));
    eq("unknown",Magic.classify(new byte[]{1},1,"x.bin"));
    eq("52504637",Magic.toHex(new byte[]{'R','P','F','7'},4));
    System.out.println("MagicTest: PASS");
  }
}
