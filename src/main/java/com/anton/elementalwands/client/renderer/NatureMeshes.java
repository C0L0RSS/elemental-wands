package com.anton.elementalwands.client.renderer;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import net.minecraft.client.render.*;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/** Approved square-beam/stepped-leaf meshes, with Minecraft pixel grain and world lighting. */
public final class NatureMeshes {
    public static final Identifier TEXTURE=Identifier.ofVanilla("textures/block/white_concrete_powder.png");
    public static final RenderLayer LAYER=RenderLayer.getEntityTranslucent(TEXTURE);
    private static final Map<String,float[]> MESHES=load();
    private static Map<String,float[]> load(){
        Map<String,float[]> meshes=new java.util.HashMap<>(load("meshes"));
        meshes.putAll(load("springbloom"));
        return Map.copyOf(meshes);
    }
    private static Map<String,float[]> load(String file){
        var stream=NatureMeshes.class.getResourceAsStream("/assets/elementalwands/nature/"+file+".json");
        if(stream==null)throw new IllegalStateException("Missing Nature meshes");
        try(var reader=new InputStreamReader(stream,StandardCharsets.UTF_8)){
            return new Gson().fromJson(reader,new TypeToken<Map<String,float[]>>(){}.getType());
        }catch(java.io.IOException e){throw new IllegalStateException(e);}
    }
    /** A mesh's raw triangles (per vertex: position, normal, red, green, blue, material), for the Storm Roc intro's Nature landing. */
    public static float[] mesh(String name){
        float[] data=MESHES.get(name);
        if(data==null)throw new IllegalArgumentException("Unknown Nature mesh "+name);
        return data;
    }
    public static void draw(String name,VertexConsumer out,MatrixStack.Entry entry,int light,
            float opacity,float reveal,Vec3d cameraLocal,boolean firstPerson){
        float[] data=MESHES.get(name);
        if(data==null)throw new IllegalArgumentException("Unknown Nature mesh "+name);
        for(int i=0;i<data.length;i+=30){
            if(reveal>=0 && Math.min(data[i+1],Math.min(data[i+11],data[i+21]))>reveal)continue;
            for(int corner=0;corner<4;corner++){
                int index=i+Math.min(corner,2)*10;
                float x=data[index],y=data[index+1],z=data[index+2];
                float nx=data[index+3],ny=data[index+4],nz=data[index+5];
                float shade=.82f+.18f*Math.max(0,ny);
                int r=Math.clamp(Math.round(data[index+6]*shade*255),0,255);
                int g=Math.clamp(Math.round(data[index+7]*shade*255),0,255);
                int b=Math.clamp(Math.round(data[index+8]*shade*255),0,255);
                float visible=opacity;
                if(cameraLocal!=null)visible*=SpellViewClearance.opacity(firstPerson,
                        cameraLocal.distanceTo(new Vec3d(x,y,z)),.08);
                int color=(Math.round(visible*255)<<24)|(r<<16)|(g<<8)|b;
                float u=Math.abs(ny)>.5?x:Math.abs(nx)>.5?z:x;
                float v=Math.abs(ny)>.5?z:y;
                out.vertex(entry,x,y,z).color(color).texture(u,v).overlay(OverlayTexture.DEFAULT_UV)
                        .light(data[index+9]==3?LightmapTextureManager.MAX_LIGHT_COORDINATE:light)
                        .normal(entry,nx,ny,nz);
            }
        }
    }
    private static final float[] RIM = {1, 0, -1, 0, 1, 0};
    /** Three little pollen crystals, attached to the model's own tilt, spin and recoil in a single draw. */
    static void crystals(MatrixStack matrices, OrderedRenderCommandQueue queue,
                         float radius, float height, float phase, float opacity) {
        int alpha = Math.round(255 * opacity) << 24;
        queue.submitCustom(matrices, LAYER, (entry, out) -> {
            for (int i = 0; i < 3; i++) {
                double angle = phase + i * (Math.PI * 2 / 3);
                float x = radius * (float) Math.cos(angle), z = radius * (float) Math.sin(angle);
                float y = height + .10f * (float) Math.sin(2 * angle);
                float r = .039f + .008f * (float) Math.cos(phase * 3 + i);
                for (int side = 0; side < 4; side++) {
                    float ax = RIM[side], az = RIM[side + 1], bx = az, bz = RIM[side + 2];
                    float nx = (ax + bx) * (2f / 3), nz = (az + bz) * (2f / 3);
                    for (int sign = -1; sign <= 1; sign += 2) {
                        int shade = sign > 0 ? (side % 2 == 0 ? 0xfff9c4 : 0xffdb45)
                                : (side % 2 == 0 ? 0xef9221 : 0x9ada3b);
                        for (int corner = 0; corner < 4; corner++) {
                            boolean first = sign > 0 ? corner == 1 : corner >= 2;
                            float px = corner == 0 ? x : x + r * (first ? ax : bx);
                            float pz = corner == 0 ? z : z + r * (first ? az : bz);
                            float py = corner == 0 ? y + sign * 2 * r : y;
                            out.vertex(entry, px, py, pz).color(alpha | shade)
                                    .texture(corner == 0 ? .12f : first ? .0f : .25f, corner == 0 ? .0f : .25f)
                                    .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE)
                                    .normal(entry, nx, sign / 3f, nz);
                        }
                    }
                }
            }
        });
    }

    private NatureMeshes(){}
}
