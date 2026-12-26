import com.google.gson.JsonObject;
import com.jogamp.opengl.GL2ES3;
import com.jogamp.opengl.GLAutoDrawable;
import com.jogamp.opengl.GLEventListener;
import com.jogamp.opengl.GLException;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import static com.jogamp.opengl.GL2ES3.*;

/**
 * Portable Lab backend. The AWT event thread owns the canvas and view. Treat
 * published worker snapshots as immutable. A repaint never advances the worker.
 * Uses the GL 3.3 / ES 3.0 subset exposed by JOGL's GL2ES3 common interface.
 */
public final class Scene implements GLEventListener {
    public volatile JsonObject snapshot;
    public final View view = new View();
    public volatile String driver = "";
    public volatile int width, height, samples;
    public volatile long frames;

    private static final int[] LIMIT = {1120,1664,2880};
    private static final int SHADOW_SIZE=2048;
    private static final int NOISE=0, DEPTH=1, LAYERS=2, KNOTS=3, LINEAR=4;
    private static final int SHADOW=0, PICTURE=1, RESOLVE=2;
    private final int[] textures=new int[5], targets=new int[3], buffers=new int[2];
    private final int[] emptyVao=new int[1];
    private Program surface, shadow, cloud, resolve;
    private Storage station, chamber, food, butter;
    private Mesh.Shape shape;
    private SceneFields fields;
    private boolean contact;
    private boolean shadowDirty;
    private int maxTexture, maxSamples, requestedSamples;

    private static final class Program {
        final int id;
        private final Map<String,Integer> positions = new HashMap<>();

        private static String read(String path, boolean es) {
            try (var in=Scene.class.getResourceAsStream("/shaders/"+path)) {
                if (in==null) throw new GLException("Missing shader "+path);
                String code=new String(in.readAllBytes(),StandardCharsets.UTF_8);
                return es ? code.replace("#version 330 core","#version 300 es") : code;
            } catch (IOException e) {
                throw new GLException("Reading "+path,e);
            }
        }

        private static void check(GL2ES3 gl, int name, String path, boolean shader) {
            int[] status=new int[1];
            if (shader) gl.glGetShaderiv(name,GL_COMPILE_STATUS,status,0);
            else gl.glGetProgramiv(name,GL_LINK_STATUS,status,0);
            if (status[0]!=0) return;
            byte[] log=new byte[16384];
            if (shader) gl.glGetShaderInfoLog(name,log.length,status,0,log,0);
            else gl.glGetProgramInfoLog(name,log.length,status,0,log,0);
            throw new GLException(path+": "+new String(log,0,status[0],StandardCharsets.UTF_8));
        }

        Program(GL2ES3 gl, String name) {
            id=gl.glCreateProgram();
            for (int type : new int[]{GL_VERTEX_SHADER,GL_FRAGMENT_SHADER}) {
                String path=name+(type==GL_VERTEX_SHADER?".vert":".frag");
                String text=read(path,gl.isGLES());
                int stage=gl.glCreateShader(type);
                try {
                    gl.glShaderSource(stage,1,new String[]{text},new int[]{text.getBytes(StandardCharsets.UTF_8).length},0);
                    gl.glCompileShader(stage);
                    check(gl,stage,path,true);
                    gl.glAttachShader(id,stage);
                } finally {
                    gl.glDeleteShader(stage);
                }
            }
            gl.glLinkProgram(id);
            check(gl,id,name,false);
            gl.glUseProgram(id);
            sampler(gl,"tex",NOISE);
            sampler(gl,"sm",DEPTH);
            sampler(gl,"layerMap",LAYERS);
            sampler(gl,"sweepMap",KNOTS);
            sampler(gl,"sceneImage",0);
        }

        private void sampler(GL2ES3 gl, String key, int slot) {
            int loc=gl.glGetUniformLocation(id,key);
            if (loc>=0) gl.glUniform1i(loc,slot);
        }

        void bind(GL2ES3 gl, SceneFields input) {
            gl.glUseProgram(id);
            for (var entry:input.uniforms.entrySet()) {
                int loc=positions.computeIfAbsent(entry.getKey(),key->gl.glGetUniformLocation(id,"u."+key));
                if (loc<0) continue;
                float[] v=entry.getValue();
                if (v.length==4) gl.glUniform4fv(loc,1,v,0);
                else gl.glUniformMatrix4fv(loc,1,false,v,0);
            }
        }
    }

    private static final class Storage {
        final int[] vao=new int[1], vbo=new int[2];
        final int count;
        Storage(GL2ES3 gl, Mesh mesh) {
            count=mesh.elements;
            gl.glGenVertexArrays(1,vao,0);
            gl.glBindVertexArray(vao[0]);
            gl.glGenBuffers(2,vbo,0);
            gl.glBindBuffer(GL_ARRAY_BUFFER,vbo[0]);
            gl.glBufferData(GL_ARRAY_BUFFER,4L*mesh.count*Mesh.STRIDE,FloatBuffer.wrap(mesh.vertices),GL_STATIC_DRAW);
            for (int i=0;i<3;i++) {
                gl.glEnableVertexAttribArray(i);
                gl.glVertexAttribPointer(i,4,GL_FLOAT,false,Mesh.STRIDE*4,16L*i);
            }
            gl.glBindBuffer(GL_ELEMENT_ARRAY_BUFFER,vbo[1]);
            gl.glBufferData(GL_ELEMENT_ARRAY_BUFFER,4L*count,IntBuffer.wrap(mesh.indices),GL_STATIC_DRAW);
            gl.glBindVertexArray(0);
            gl.glBindBuffer(GL_ARRAY_BUFFER,0);
        }

        void draw(GL2ES3 gl) {
            gl.glBindVertexArray(vao[0]);
            gl.glDrawElements(GL_TRIANGLES,count,GL_UNSIGNED_INT,0L);
        }

        void delete(GL2ES3 gl) {
            gl.glDeleteVertexArrays(1,vao,0);
            gl.glDeleteBuffers(2,vbo,0);
        }
    }

    private int limit(GL2ES3 gl, int name) {
        int[] answer=new int[1];
        gl.glGetIntegerv(name,answer,0);
        return answer[0];
    }

    // EGL can select a hardware device despite a request for software rendering.
    // Check the current context before compiling shaders or submitting any draws.
    static void checkLinuxRenderer(String renderer, String version, boolean softwareOnly) {
        String device=renderer.toLowerCase(java.util.Locale.ROOT);
        if (softwareOnly && !(device.startsWith("llvmpipe") || device.startsWith("softpipe")))
            throw new GLException("Software rendering requested but Mesa selected "+renderer+
                    ". Stopping before drawing.");
        if (device.contains("v3d") && version.contains("Mesa 24.2.8"))
            throw new GLException("V3D on Mesa 24.2.8 failed the Lab drawing probe. "+
                    "This driver combination is unsupported.");
    }

    @Override public void init(GLAutoDrawable drawable) {
        GL2ES3 gl=drawable.getGL().getGL2ES3();
        driver=gl.glGetString(GL_VENDOR)+" · "+gl.glGetString(GL_RENDERER)+" · "+gl.glGetString(GL_VERSION);
        System.out.println(driver);
        if (System.getProperty("os.name","").startsWith("Linux"))
            checkLinuxRenderer(gl.glGetString(GL_RENDERER),gl.glGetString(GL_VERSION),
                    Boolean.parseBoolean(System.getenv("LAB_SOFTWARE")));
        int major=limit(gl,GL_MAJOR_VERSION), minor=limit(gl,GL_MINOR_VERSION);
        if (major<3 || (!gl.isGLES() && major==3 && minor<3))
            throw new GLException("OpenGL 3.3 or OpenGL ES 3 is required. Reported "+driver);
        maxTexture=Math.min(limit(gl,GL_MAX_TEXTURE_SIZE),limit(gl,GL_MAX_RENDERBUFFER_SIZE));
        maxSamples=limit(gl,GL_MAX_SAMPLES);
        if (maxTexture<SHADOW_SIZE) throw new GLException("Requires 2048 px textures");
        if (!gl.isGLES()) gl.glDisable(GL_FRAMEBUFFER_SRGB);
        surface=new Program(gl,"surface");
        shadow=new Program(gl,"shadow");
        cloud=new Program(gl,"cloud");
        resolve=new Program(gl,"resolve");
        gl.glGenTextures(textures.length,textures,0);
        gl.glGenFramebuffers(targets.length,targets,0);
        gl.glGenRenderbuffers(buffers.length,buffers,0);
        gl.glGenVertexArrays(1,emptyVao,0);
        station=new Storage(gl,Mesh.station());
        butter=new Storage(gl,Mesh.butter());
        for (int i=0;i<textures.length;i++) {
            gl.glBindTexture(GL_TEXTURE_2D,textures[i]);
            int filter=i==LAYERS || i==KNOTS ? GL_NEAREST : GL_LINEAR;
            int wrap=i==NOISE ? GL_REPEAT:GL_CLAMP_TO_EDGE;
            gl.glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,filter);
            gl.glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,filter);
            gl.glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,wrap);
            gl.glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,wrap);
        }
        // Same 32-bit LCG and 256² noise texture as the Metal renderer.
        Mesh.Seed seed=new Mesh.Seed(4259183);
        byte[] pattern=new byte[256*256*4];
        for (int i=0;i<pattern.length;i++) pattern[i]=(byte)(seed.unit()*255);
        gl.glBindTexture(GL_TEXTURE_2D,textures[NOISE]);
        gl.glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA8,256,256,0,GL_RGBA,GL_UNSIGNED_BYTE,ByteBuffer.wrap(pattern));
        gl.glBindTexture(GL_TEXTURE_2D,textures[DEPTH]);
        gl.glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_COMPARE_MODE,GL_COMPARE_REF_TO_TEXTURE);
        gl.glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_COMPARE_FUNC,GL_LEQUAL);
        gl.glTexImage2D(GL_TEXTURE_2D,0,GL_DEPTH_COMPONENT24,SHADOW_SIZE,SHADOW_SIZE,0,
                GL_DEPTH_COMPONENT,GL_UNSIGNED_INT,null);
        gl.glBindFramebuffer(GL_FRAMEBUFFER,targets[SHADOW]);
        gl.glFramebufferTexture2D(GL_FRAMEBUFFER,GL_DEPTH_ATTACHMENT,GL_TEXTURE_2D,textures[DEPTH],0);
        gl.glDrawBuffers(1,new int[]{GL_NONE},0);
        gl.glReadBuffer(GL_NONE);
        requireTarget(gl,"Shadow");
        gl.glBindFramebuffer(GL_FRAMEBUFFER,gl.getDefaultDrawFramebuffer());
        gl.glBindTexture(GL_TEXTURE_2D,0);
        gl.glDepthFunc(GL_LEQUAL);
        gl.glClearDepthf(1);
        gl.glBlendFuncSeparate(GL_SRC_ALPHA,GL_ONE_MINUS_SRC_ALPHA,GL_ONE,GL_ONE_MINUS_SRC_ALPHA);
        gl.glUseProgram(0);
    }

    private static void requireTarget(GL2ES3 gl, String what) {
        int status=gl.glCheckFramebufferStatus(GL_FRAMEBUFFER);
        if (status!=GL_FRAMEBUFFER_COMPLETE)
            throw new GLException(what+" framebuffer incomplete, GL 0x"+Integer.toHexString(status));
    }

    private void size(GL2ES3 gl, int w, int h) {
        int q=Math.clamp(view.quality,0,2);
        double scale=Math.min(q==0?.70:1,Math.min((double)LIMIT[q]/w,(double)maxTexture/Math.max(w,h)));
        int x=Math.max(1,(int)Math.round(w*scale)), y=Math.max(1,(int)Math.round(h*scale));
        int request=Math.max(1,Math.min(1<<q,maxSamples));
        if (width==x && height==y && requestedSamples==request) return;
        width=x; height=y; requestedSamples=request;
        gl.glBindTexture(GL_TEXTURE_2D,textures[LINEAR]);
        gl.glTexImage2D(GL_TEXTURE_2D,0,GL_SRGB8_ALPHA8,x,y,0,GL_RGBA,GL_UNSIGNED_BYTE,null);
        gl.glBindFramebuffer(GL_FRAMEBUFFER,targets[RESOLVE]);
        gl.glFramebufferTexture2D(GL_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,textures[LINEAR],0);
        requireTarget(gl,"Linear colour");
        gl.glBindFramebuffer(GL_FRAMEBUFFER,targets[PICTURE]);
        int[] actual=new int[2];
        // Some drivers round a 2x request up to 4x. Record the actual count.
        for (int i=0;i<2;i++) {
            int format=i==0?GL_SRGB8_ALPHA8:GL_DEPTH_COMPONENT24;
            gl.glBindRenderbuffer(GL_RENDERBUFFER,buffers[i]);
            if (request>1) gl.glRenderbufferStorageMultisample(GL_RENDERBUFFER,request,format,x,y);
            else gl.glRenderbufferStorage(GL_RENDERBUFFER,format,x,y);
            gl.glFramebufferRenderbuffer(GL_FRAMEBUFFER,i==0?GL_COLOR_ATTACHMENT0:GL_DEPTH_ATTACHMENT,
                    GL_RENDERBUFFER,buffers[i]);
            gl.glGetRenderbufferParameteriv(GL_RENDERBUFFER,GL_RENDERBUFFER_SAMPLES,actual,i);
        }
        if (actual[0]!=actual[1]) {
            for (int i=0;i<2;i++) {
                gl.glBindRenderbuffer(GL_RENDERBUFFER,buffers[i]);
                gl.glRenderbufferStorage(GL_RENDERBUFFER,i==0?GL_SRGB8_ALPHA8:GL_DEPTH_COMPONENT24,x,y);
            }
            actual[0]=0;
        }
        samples=Math.max(1,actual[0]);
        requireTarget(gl,"Scene");
        gl.glBindRenderbuffer(GL_RENDERBUFFER,0);
    }

    private void data(GL2ES3 gl, int unit, int cols, float[] table) {
        int height=table.length/(cols*4);
        if (height>maxTexture)
            throw new GLException("Observation exceeds the "+maxTexture+"-row texture limit. Reduce cells per column.");
        gl.glBindTexture(GL_TEXTURE_2D,textures[unit]);
        gl.glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA32F,cols,height,0,GL_RGBA,GL_FLOAT,FloatBuffer.wrap(table));
    }

    private void update(GL2ES3 gl, JsonObject snapshot) {
        if (fields==null || fields.source!=snapshot) {
            SceneFields next=new SceneFields(snapshot);
            data(gl,LAYERS,4,next.layers);
            data(gl,KNOTS,2,next.rows);
            fields=next;
            shadowDirty=true;
        }
        Mesh.Shape next=fields.shape(view.cut);
        if (!next.equals(shape)) {
            if (food!=null) food.delete(gl);
            Mesh mesh=next.mesh();
            food=mesh==null ? null:new Storage(gl,mesh);
            shape=next;
            shadowDirty=true;
        }
        if (fields.inside && chamber==null) chamber=new Storage(gl,Mesh.chamber());
        if (contact!=view.contact) {
            contact=view.contact;
            shadowDirty=true;
        }
        fields.position(view,width,height);
    }

    private void geometry(GL2ES3 gl) {
        (fields.inside ? chamber : station).draw(gl);
        if (food!=null) food.draw(gl);
        if (fields.block()) butter.draw(gl);
    }

    @Override public void display(GLAutoDrawable drawable) {
        JsonObject s=snapshot;
        int w=drawable.getSurfaceWidth(), h=drawable.getSurfaceHeight();
        if (w<=0 || h<=0) return;
        GL2ES3 gl=drawable.getGL().getGL2ES3();
        gl.glClearColor(.035f,.028f,.024f,1);
        if (s==null) { gl.glClear(GL_COLOR_BUFFER_BIT); return; }
        gl.glActiveTexture(GL_TEXTURE0);
        size(gl,w,h);
        update(gl,s);
        for (int i=0;i<=KNOTS;i++) {
            gl.glActiveTexture(GL_TEXTURE0+i);
            gl.glBindTexture(GL_TEXTURE_2D,textures[i]);
        }
        gl.glEnable(GL_DEPTH_TEST);
        gl.glDepthMask(true);
        if (shadowDirty) {
            gl.glBindFramebuffer(GL_FRAMEBUFFER,targets[SHADOW]);
            gl.glViewport(0,0,SHADOW_SIZE,SHADOW_SIZE);
            gl.glClear(GL_DEPTH_BUFFER_BIT);
            gl.glEnable(GL_POLYGON_OFFSET_FILL);
            gl.glPolygonOffset(.65f,2);
            shadow.bind(gl,fields);
            geometry(gl);
            gl.glDisable(GL_POLYGON_OFFSET_FILL);
            shadowDirty=false;
        }
        if (!gl.isGLES()) gl.glEnable(GL_FRAMEBUFFER_SRGB);
        gl.glBindFramebuffer(GL_FRAMEBUFFER,targets[PICTURE]);
        gl.glViewport(0,0,width,height);
        gl.glClear(GL_COLOR_BUFFER_BIT|GL_DEPTH_BUFFER_BIT);
        gl.glEnable(GL_BLEND);
        surface.bind(gl,fields);
        geometry(gl);
        gl.glBindVertexArray(emptyVao[0]);
        if ((fields.steam() || fields.plume()) && view.field==0 && !(shape.intervals()>0 && view.contactMap)) {
            gl.glDepthMask(false);
            cloud.bind(gl,fields);
            gl.glDrawArraysInstanced(GL_TRIANGLES,0,6,fields.plume()?68:42);
            gl.glDepthMask(true);
        }
        gl.glDisable(GL_BLEND);
        gl.glDisable(GL_DEPTH_TEST);
        gl.glBindFramebuffer(GL_DRAW_FRAMEBUFFER,targets[RESOLVE]);
        gl.glBlitFramebuffer(0,0,width,height,0,0,width,height,GL_COLOR_BUFFER_BIT,GL_NEAREST);
        if (!gl.isGLES()) gl.glDisable(GL_FRAMEBUFFER_SRGB);
        gl.glBindFramebuffer(GL_FRAMEBUFFER,gl.getDefaultDrawFramebuffer());
        gl.glViewport(0,0,w,h);
        gl.glActiveTexture(GL_TEXTURE0);
        gl.glBindTexture(GL_TEXTURE_2D,textures[LINEAR]);
        gl.glUseProgram(resolve.id);
        gl.glDrawArrays(GL_TRIANGLES,0,3);
        gl.glBindVertexArray(0);
        gl.glUseProgram(0);
        frames++;
    }

    @Override public void reshape(GLAutoDrawable drawable, int x, int y, int w, int h) {
        // Inspect physical pixel size at the next frame so quality and DPI share one resize path.
    }

    @Override public void dispose(GLAutoDrawable drawable) {
        GL2ES3 gl=drawable.getGL().getGL2ES3();
        for (Storage storage:new Storage[]{station,chamber,butter,food}) if (storage!=null) storage.delete(gl);
        for (Program program:new Program[]{surface,shadow,cloud,resolve}) if (program!=null) gl.glDeleteProgram(program.id);
        gl.glDeleteVertexArrays(1,emptyVao,0);
        gl.glDeleteFramebuffers(targets.length,targets,0);
        gl.glDeleteTextures(textures.length,textures,0);
        gl.glDeleteRenderbuffers(buffers.length,buffers,0);
        station=chamber=butter=food=null;
        surface=shadow=cloud=resolve=null;
        fields=null; shape=null;
        width=height=requestedSamples=0;
    }
}
