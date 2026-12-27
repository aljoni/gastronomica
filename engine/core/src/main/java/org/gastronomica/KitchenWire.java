package org.gastronomica;

import java.io.*;
import java.lang.reflect.*;
import java.nio.ByteBuffer;
import java.util.*;
import java.util.zip.CRC32;

/**
 * GKI1, GKI2 and cell frames. Local checkpoints only. Decode a closed, code-defined tree of records.
 * No class names or object references from the file are resolved dynamically.
 * Field order, event names and nested formats form part of the version.
 */
final class KitchenWire {
    private KitchenWire() {}
    private static final int MAGIC=0x474b4931, MAX=64*1024*1024, COUNT=32768;
    private static final ClassValue<Shape> shapes=new ClassValue<>() {
        protected Shape computeValue(Class<?> type) {
            if (!type.isRecord()) throw new IllegalStateException("Unknown record schema "+type);
            var fields=type.getRecordComponents();
            try {
                return new Shape(fields,type.getDeclaredConstructor(Arrays.stream(fields)
                        .map(RecordComponent::getType).toArray(Class<?>[]::new)));
            } catch (ReflectiveOperationException ex) { throw new IllegalStateException(ex); }
        }
    };
    private record Shape(RecordComponent[] fields, Constructor<?> constructor) {}

    private static void write(DataOutputStream out,Class<?> type,Object value) throws ReflectiveOperationException,IOException {
        Objects.requireNonNull(value,"Incomplete state");
        if (type==int.class) out.writeInt((int)value);
        else if (type==long.class) out.writeLong((long)value);
        else if (type==double.class) {
            if (!Double.isFinite((double)value)) throw new IllegalArgumentException("Nonfinite state");
            out.writeDouble((double)value);
        } else if (type==boolean.class) out.writeBoolean((boolean)value);
        else if (type==String.class) out.writeUTF((String)value);
        else if (type.isEnum()) out.writeUTF(((Enum<?>)value).name());
        else if (type==byte[].class) {
            var raw=(byte[])value;
            out.writeInt(raw.length); out.write(raw);
        } else if (type.isArray()) {
            int n=Array.getLength(value);
            if (n>COUNT) throw new IllegalArgumentException("Array limit");
            out.writeInt(n);
            for (int i=0;i<n;i++) write(out,type.componentType(),Array.get(value,i));
        } else {
            if (type.isSealed()) { type=value.getClass(); out.writeUTF(type.getSimpleName()); }
            for (var field:shapes.get(type).fields) write(out,field.getType(),field.getAccessor().invoke(value));
        }
        if (out.size()>MAX-4) throw new IllegalArgumentException("Checkpoint too large");
    }

    private static Object read(DataInputStream in,Class<?> type) throws ReflectiveOperationException,IOException {
        if (type==int.class) return in.readInt();
        if (type==long.class) return in.readLong();
        if (type==double.class) {
            double x=in.readDouble();
            if (!Double.isFinite(x)) throw new IllegalArgumentException("Nonfinite state");
            return x;
        }
        if (type==boolean.class) {
            int flag=in.readUnsignedByte();
            if (flag>1) throw new IOException("Malformed flag");
            return flag==1;
        }
        if (type==String.class) return in.readUTF();
        if (type.isEnum()) {
            String name=in.readUTF();
            for (Object x:type.getEnumConstants()) if (((Enum<?>)x).name().equals(name)) return x;
            throw new IOException("Unknown enum value");
        }
        if (type.isArray()) {
            int n=in.readInt();
            if (n<0 || n>in.available()) throw new IOException("Bad field length");
            if (type==byte[].class) return in.readNBytes(n);
            if (n>COUNT) throw new IOException("Array limit");
            Object a=Array.newInstance(type.componentType(),n);
            for (int i=0;i<n;i++) Array.set(a,i,read(in,type.componentType()));
            return a;
        }
        if (type.isSealed()) {
            String tag=in.readUTF();
            type=Arrays.stream(type.getPermittedSubclasses()).filter(c->c.getSimpleName().equals(tag))
                    .findFirst().orElseThrow(()->new IOException("Unknown operation"));
        }
        var schema=shapes.get(type);
        var values=new Object[schema.fields.length];
        for (int i=0;i<values.length;i++) values[i]=read(in,schema.fields[i].getType());
        return schema.constructor.newInstance(values);
    }

    static byte[] encode(Record root) { return encode(root,MAGIC); }
    static byte[] encode(Record root,int magic) {
        try {
            var bytes=new ByteArrayOutputStream();
            var out=new DataOutputStream(bytes);
            out.writeInt(magic);
            write(out,root.getClass(),root);
            var crc=new CRC32();
            crc.update(bytes.toByteArray()); out.writeInt((int)crc.getValue());
            return bytes.toByteArray();
        } catch (IOException | ReflectiveOperationException e) {
            throw new IllegalArgumentException("Cannot encode kitchen",e);
        }
    }
    static <T extends Record> T decode(byte[] bytes,Class<T> schema) {
        return decode(bytes,schema,MAGIC);
    }
    static <T extends Record> T decode(byte[] bytes,Class<T> schema,int magic) {
        int n=bytes.length-4;
        if(n<4 || bytes.length>MAX) throw new IllegalArgumentException("Invalid kitchen length");
        var crc=new CRC32(); crc.update(bytes,0,n);
        if((int)crc.getValue()!=ByteBuffer.wrap(bytes).getInt(n))
            throw new IllegalArgumentException("Kitchen checksum mismatch");
        try (var in=new DataInputStream(new ByteArrayInputStream(bytes,0,n))) {
            if(in.readInt()!=magic) throw new IOException("Unsupported kitchen version");
            var result=schema.cast(read(in,schema));
            if(in.available()!=0) throw new IOException("Trailing bytes");
            return result;
        } catch (IOException | ReflectiveOperationException e) {
            throw new IllegalArgumentException("Invalid kitchen state",e);
        }
    }
}
