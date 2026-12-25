"""Reads the .res files of ICU (little endian, formatVersion 2 and 3) and writes them as the text that genrb takes. For languages.py."""
import struct
class Alias(str): pass
class Ints(list): pass
class Bin(bytes): pass
def body(b): return struct.unpack_from('<H',b)[0]
class Res:
    def __init__(s,b,pool=None):
        s.head=body(b); s.b=b=b[s.head:]; s.pool=pool
        s.root,=struct.unpack_from('<I',b,0); ln=struct.unpack_from('<I',b,4)[0]&0xff
        s.idx=struct.unpack_from('<%dI'%ln,b,4)
        s.keysTop=s.idx[1]*4; s.sixteen=s.keysTop
        s.att=s.idx[5] if ln>5 else 0
        s.usesPool=bool(s.att&4); s.isPool=bool(s.att&2); s.noFall=bool(s.att&1)
        s.localKeys=4+4*ln
        # strings shared in the pool
        full=s.idx[0]>>8
        full|=(s.att&0xf000)<<12
        s.poolStr=full; s.pool16=s.att>>16
    def key16(s,o):
        lim=s.keysTop if s.keysTop>s.localKeys else 0
        if o<lim: return s.cstr(s.b,o)
        return s.cstr(s.pool.b,o-lim+s.pool.localKeys)
    def key32(s,o):
        if o>=0: return s.cstr(s.b,o)
        return s.cstr(s.pool.b,(o&0x7fffffff)+s.pool.localKeys)
    @staticmethod
    def cstr(b,o): return b[o:b.index(0,o)].decode()
    def str16(s,o):
        if s.usesPool:
            if o<s.poolStr: return s.pool._s16(o)
            o-=s.poolStr
        return s._s16(o)
    def _s16(s,o):
        p=s.sixteen+o*2; b=s.b; f,=struct.unpack_from('<H',b,p)
        if f&0xfc00!=0xdc00:
            e=p
            while b[e]|b[e+1]: e+=2
            return b[p:e].decode('utf-16le','surrogatepass')
        if f<0xdfef: n=f&0x3ff;p+=2
        elif f<0xdfff: n=((f-0xdfef)<<16)|struct.unpack_from('<H',b,p+2)[0];p+=4
        else: n=(struct.unpack_from('<H',b,p+2)[0]<<16)|struct.unpack_from('<H',b,p+4)[0];p+=6
        return b[p:p+2*n].decode('utf-16le','surrogatepass')
    def get(s,r=None):
        r=s.root if r is None else r
        t=r>>28;o=r&0xfffffff;b=s.b
        if t==6: return s.str16(o)
        if t==0:
            if o==0:return ''
            n,=struct.unpack_from('<I',b,o*4);return b[o*4+4:o*4+4+2*n].decode('utf-16le','surrogatepass')
        if t==3:
            if o==0:return Alias('')
            n,=struct.unpack_from('<I',b,o*4);return Alias(b[o*4+4:o*4+4+2*n].decode('utf-16le'))
        if t==7: return o-(1<<28) if o>>27 else o
        if t==1:
            if o==0:return Bin(b'')
            n,=struct.unpack_from('<I',b,o*4);return Bin(b[o*4+4:o*4+4+n])
        if t==14:
            if o==0:return Ints()
            n,=struct.unpack_from('<I',b,o*4);return Ints(struct.unpack_from('<%di'%n,b,o*4+4))
        if t==2:
            if o==0:return {}
            p=o*4;n,=struct.unpack_from('<H',b,p);ks=struct.unpack_from('<%dH'%n,b,p+2);p+=2+2*n+(2 if n%2==0 else 0)
            rs=struct.unpack_from('<%dI'%n,b,p);return {s.key16(k):s.get(x) for k,x in zip(ks,rs)}
        if t==4:
            if o==0:return {}
            p=o*4;n,=struct.unpack_from('<I',b,p);ks=struct.unpack_from('<%di'%n,b,p+4);rs=struct.unpack_from('<%dI'%n,b,p+4+4*n)
            return {s.key32(k):s.get(x) for k,x in zip(ks,rs)}
        if t==5:
            p=s.sixteen+2*o;n,=struct.unpack_from('<H',b,p);ks=struct.unpack_from('<%dH'%n,b,p+2);rs=struct.unpack_from('<%dH'%n,b,p+2+2*n)
            return {s.key16(k):s.str16(s.up(x)) for k,x in zip(ks,rs)}
        if t==8:
            if o==0:return []
            n,=struct.unpack_from('<I',b,o*4);return [s.get(x) for x in struct.unpack_from('<%dI'%n,b,o*4+4)]
        if t==9:
            p=s.sixteen+2*o;n,=struct.unpack_from('<H',b,p);return [s.str16(s.up(x)) for x in struct.unpack_from('<%dH'%n,b,p+2)]
        raise Exception(t)
    def up(s,x): # 16-bit string index: above pool16 are local
        return x if not s.usesPool or x<s.pool16 else x-s.pool16+s.poolStr
def txt(k,v,d=0):
    """ICU source text, for genrb."""
    q=lambda x:'"'+''.join(c if c not in '"\\' and ' '<=c<'\x7f' else '\\u%04X'%ord(c) if ord(c)<65536 else '\\U%08X'%ord(c) for c in x)+'"'
    n='' if k is None else (q(k))
    if isinstance(v,Alias): return f'{n}:alias{{{q(v)}}}\n'
    if isinstance(v,str): return f'{n}{{{q(v)}}}\n' if k is not None else q(v)+',\n'
    if isinstance(v,Ints): return f'{n}:intvector{{{",".join(map(str,v))}}}\n'
    if isinstance(v,int): return f'{n}:int{{{v}}}\n'
    if isinstance(v,Bin): return f'{n}:bin{{"{v.hex()}"}}\n'
    if isinstance(v,dict): return f'{n}:table{{\n'+''.join(txt(a,b) for a,b in v.items())+'}\n'
    return f'{n}:array{{\n'+''.join(txt(None,b) for b in v)+'}\n'
