package com.postlain.gtavintelligence;

import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * Minimal metadata-only RPF7 table reader, based on the documented file layout in
 * RatPrez/ragekit (MIT). RPF7 table parsing logic is an adaptation of its parser.\n * See LICENSES/RAGEKIT-MIT.txt for attribution. No decryption or entry extraction.
 *
 * Reads at most MAX_TABLE_BYTES plus the 16-byte header from a forward-only SAF
 * InputStream. Never loads archive payloads, including 2+ GB files, into memory.
 */
public final class Rpf7Reader {
    private Rpf7Reader() { }
    private static final long MAX_TABLE_BYTES = 8L * 1024 * 1024;
    private static final int MAX_ENTRIES = 150000;
    public static final class Entry {
        public final int index;
        public final String path, kind;
        public final long offsetBytes, storedBytes;
        Entry(int index, String path, String kind, long offsetBytes, long storedBytes) {
            this.index = index; this.path = path; this.kind = kind;
            this.offsetBytes = offsetBytes; this.storedBytes = storedBytes;
        }
    }
    public static final class Result {
        public final long entryCount, namesBytes;
        public final String encryption, status;
        public final List<Entry> entries;
        Result(long count,long names,String enc,String state,List<Entry> rows) {
            entryCount=count;namesBytes=names;encryption=enc;status=state;entries=rows;
        }
    }
    static void readFully(InputStream stream, byte[] out) throws IOException {
        int done=0;
        while(done<out.length) {
            int n=stream.read(out,done,out.length-done);
            if(n < 0) throw new EOFException("Truncated RPF table");
            if(n == 0) {
                int one=stream.read();
                if(one<0) throw new EOFException("Truncated RPF table");
                out[done++]=(byte)one;
            } else done+=n;
        }
    }
    static String name(byte[] pool, long offset) throws IOException {
        if(offset<0 || offset>=pool.length) throw new IOException("Name offset out of bounds");
        int start=(int)offset;
        int end=start;
        while(end<pool.length && pool[end]!=0) {
            if(end-start>255) throw new IOException("Oversized RPF entry name");
            end++;
        }
        if(end==pool.length) throw new IOException("Unterminated RPF name");
        return new String(pool,start,end-start,StandardCharsets.UTF_8);
    }

    public static Result read(InputStream in,long archiveBytes) throws IOException {
        byte[] h=new byte[16];
        readFully(in,h);
        if(h[0]!='7'||h[1]!='F'||h[2]!='P'||h[3]!='R')
            throw new IOException("Not little-endian RPF7");
        long count=Magic.u32(h,4), namesBytes=Magic.u32(h,8), enc=Magic.u32(h,12);
        String encryption = enc==0x4e45504fL?"OPEN":enc==0x0fefffffL?"NG":
                enc==0x0ffffff9L?"AES":enc==0?"NONE":"OTHER";
        long tableBytes=count*16L+namesBytes;
        if(count==0 || count>MAX_ENTRIES || tableBytes>MAX_TABLE_BYTES
                || archiveBytes<16 || tableBytes>archiveBytes-16)
            throw new IOException("Invalid or oversized RPF header/table");
        if(!encryption.equals("OPEN") && !encryption.equals("NONE"))
            return new Result(count,namesBytes,encryption,"encrypted_or_unsupported",new ArrayList<>());
        byte[] table=new byte[(int)(count*16)];
        byte[] names=new byte[(int)namesBytes];
        readFully(in,table);
        readFully(in,names);
        int size=(int)count;
        int[] first=new int[size], children=new int[size];
        String[] labels=new String[size], kinds=new String[size];
        long[] offsets=new long[size], stored=new long[size];
        for(int i=0;i<size;i++) {
            int at=i*16;
            long y=Magic.u32(table,at), x=Magic.u32(table,at+4);
            long nameOffset;
            if(x==0x7fffff00L) {
                kinds[i]="directory";nameOffset=y;
                long fst=Magic.u32(table,at+8), num=Magic.u32(table,at+12);
                if(fst>count || num>count-fst) throw new IOException("Invalid directory child bounds");
                first[i]=(int)fst;children[i]=(int)num;
            } else {
                nameOffset=(table[at]&255)|((table[at+1]&255)<<8);
                stored[i]=(table[at+2]&255L)|((table[at+3]&255L)<<8)|((table[at+4]&255L)<<16);
                long blocks=(table[at+5]&255L)|((table[at+6]&255L)<<8)|((table[at+7]&255L)<<16);
                if((x & 0x80000000L)!=0) blocks &= 0x7fffffL;
                offsets[i]=blocks*512L;
                kinds[i]=(x & 0x80000000L)!=0?"resource":"binary";
                if(kinds[i].equals("binary") && stored[i]==0) stored[i]=Magic.u32(table,at+8);
                // Resource sentinel 0xffffff encodes stored length elsewhere; do not read payload.
                if(offsets[i] > archiveBytes || (stored[i]!=0xffffffL && stored[i]>archiveBytes-offsets[i]))
                    throw new IOException("RPF entry range exceeds archive");
                if(kinds[i].equals("binary") && Magic.u32(table,at+12)>1)
                    throw new IOException("Invalid binary flags");
            }
            labels[i]=name(names,nameOffset);
        }
        if(!"directory".equals(kinds[0])) throw new IOException("No root directory");
        ArrayDeque<Integer> queue=new ArrayDeque<>();
        boolean[] seen=new boolean[size];
        String[] paths=new String[size];
        paths[0]="";seen[0]=true;queue.add(0);
        while(!queue.isEmpty()) {
            int parent=queue.removeFirst();
            for(int child=first[parent];child<first[parent]+children[parent];child++) {
                if(seen[child]) throw new IOException("Repeated or cyclic directory edge");
                seen[child]=true;
                paths[child]=paths[parent].isEmpty()?labels[child]:paths[parent]+"/"+labels[child];
                if("directory".equals(kinds[child])) queue.add(child);
            }
        }
        ArrayList<Entry> rows=new ArrayList<>(size);
        for(int i=1;i<size;i++) {
            if(!seen[i]) throw new IOException("Unreachable RPF entry");
            rows.add(new Entry(i,paths[i],kinds[i],offsets[i],stored[i]));
        }
        return new Result(count,namesBytes,encryption,"indexed",rows);
    }
}
