import com.postlain.gtavintelligence.Rpf7Reader;
import com.postlain.gtavintelligence.Magic;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Arrays;
public final class Rpf7ReaderTest {
    static void u32(byte[] d,int p,long v) {
        for(int i=0;i<4;i++) d[p+i]=(byte)(v>>>(8*i));
    }
    static byte[] fixture(boolean encrypted) {
        byte[] name = new byte[]{0,'a','.','t','x','t',0};
        byte[] data=new byte[1024];
        data[0]='7';data[1]='F';data[2]='P';data[3]='R';
        u32(data,4,2);u32(data,8,name.length);
        u32(data,12,encrypted?0x0fefffffL:0x4e45504fL);
        u32(data,16+4,0x7fffff00L);
        u32(data,16+8,1);u32(data,16+12,1);
        data[32]=1;data[34]=4;data[37]=1; // name offset=1, stored bytes=4, at block 1
        System.arraycopy(name,0,data,48,name.length);
        return data;
    }
    static void check(boolean b) {if(!b) throw new AssertionError();}
    public static void main(String[] args) throws Exception {
        byte[] a=fixture(false);
        check(Magic.classify(a,32,"sample.rpf").equals("rpf7_open"));
        Rpf7Reader.Result r=Rpf7Reader.read(new ByteArrayInputStream(a),a.length);
        check(r.entryCount==2 && r.entries.size()==1);
        check(r.entries.get(0).path.equals("a.txt"));
        check(r.entries.get(0).offsetBytes==512);
        check(r.entries.get(0).storedBytes==4);
        byte[] b=fixture(true);
        check(Magic.classify(b,32,"sample.rpf").equals("rpf7_ng"));
        check(Rpf7Reader.read(new ByteArrayInputStream(b),b.length).status.equals("encrypted_or_unsupported"));
        byte[] bad=Arrays.copyOf(a,a.length);
        u32(bad,8,0x7fffffffL);
        try {Rpf7Reader.read(new ByteArrayInputStream(bad),bad.length);throw new AssertionError("accepted invalid length");}
        catch(IOException expected) {}
        System.out.println("Rpf7ReaderTest: PASS");
    }
}
