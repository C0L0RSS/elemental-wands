package com.anton.elementalwands.client.renderer;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Vector3f;

/** Spell geometry with flat faces for the forged daggers and beveled faces for stone. */
record SpellCuboid(float x, float y, float z, float w, float h, float d, int color) {
    void draw(MatrixStack.Entry m, VertexConsumer out, int light) {
        float x=this.x-w/2,y=this.y-h/2,z=this.z-d/2,X=x+w,Y=y+h,Z=z+d;
        quad(out,m,light,color,0,1,0,new float[]{x,Y,z,x,Y,Z,X,Y,Z,X,Y,z});
        quad(out,m,light,color,0,-1,0,new float[]{x,y,Z,x,y,z,X,y,z,X,y,Z});
        quad(out,m,light,color,0,0,-1,new float[]{x,y,z,x,Y,z,X,Y,z,X,y,z});
        quad(out,m,light,color,0,0,1,new float[]{X,y,Z,X,Y,Z,x,Y,Z,x,y,Z});
        quad(out,m,light,color,-1,0,0,new float[]{x,y,Z,x,Y,Z,x,Y,z,x,y,z});
        quad(out,m,light,color,1,0,0,new float[]{X,y,z,X,Y,z,X,Y,Z,X,y,Z});
    }
    private static void quad(VertexConsumer out,MatrixStack.Entry m,int light,int color,float nx,float ny,float nz,float[] p){
        for(int i=0;i<4;i++)out.vertex(m,p[i*3],p[i*3+1],p[i*3+2]).color(color).texture(i<2?0:1,i%3==0?0:1)
                .overlay(OverlayTexture.DEFAULT_UV).light(light).normal(m,nx,ny,nz);
    }

    /** A baked piece of shale. Clip the corners unequally and bevel the top edge into a smaller face.
     * UVs run across the whole cap and around the sides, so the grain follows the slab when it turns. */
    static final class Shale {
        /** Atlas coordinates are baked once, with a half-texel inset at each tile boundary. */
        record Tile(int x, int y, int size, int atlas) {
            Vertex vertex(Vector3f point, float u, float v) {
                return new Vertex(point, (x + .5f + u * (size - 1)) / atlas, (y + .5f + v * (size - 1)) / atlas);
            }
        }
        private record Vertex(Vector3f point, float u, float v) {}

        private static Vertex vertex(Tile tile, Vector3f point, float u, float v) {
            return tile == null ? new Vertex(point, u, v) : tile.vertex(point, u, v);
        }
        private record Face(Vertex a, Vertex b, Vertex c, Vertex d, Vector3f normal, int tint) {}
        private final List<Face> faces = new ArrayList<>();

        Shale(double x, double y, double z, double w, double h, double d,
                    double pitch, double yaw, double roll, double cut, int tint) {
            this(x, y, z, w, h, d, pitch, yaw, roll, cut, tint, null);
        }

        Shale(double x, double y, double z, double w, double h, double d,
                    double pitch, double yaw, double roll, double cut, int tint, Tile tile) {
            double[][] edge = {{-1 + cut, -1}, {-1, -1 + cut}, {-1, 1 - cut * .75}, {-1 + cut, 1},
                    {1 - cut, 1}, {1, 1 - cut}, {1, -1 + cut * 1.14}, {1 - cut * .83, -1}};
            Vertex[][] layers = new Vertex[3][8];
            for (int j = 0; j < 3; j++) {
                double r = j == 2 ? .79 : j == 0 ? .91 : 1;
                double height = j == 0 ? -.5 : j == 1 ? .21 : .5;
                for (int i = 0; i < 8; i++) {
                    double u = edge[i][0] * r, v = edge[i][1] * r;
                    var point = new Vector3f((float)(u*w/2), (float)(h*height), (float)(v*d/2))
                            .rotateX((float)pitch).rotateZ((float)roll).rotateY((float)yaw).add((float)x,(float)y,(float)z);
                    layers[j][i] = vertex(tile, point, (float)(.5 + u*.5), (float)(.5 + v*.5));
                }
            }
            for (int i = 1; i < 7; i += 2) {
                face(layers[2][0], layers[2][i], layers[2][i+1], layers[2][i+2], tint);
                face(layers[0][0], layers[0][i+2], layers[0][i+1], layers[0][i], tint);
            }
            for (int j = 0; j < 2; j++) for (int i = 0; i < 8; i++) {
                int k = (i+1)%8;
                float u = (i%2) * .5f, v = j == 0 ? 1 : .31f, top = j == 0 ? .31f : 0;
                face(vertex(tile, layers[j][i].point, u, v), vertex(tile, layers[j][k].point, u+.5f, v),
                        vertex(tile, layers[j+1][k].point, u+.5f, top),
                        vertex(tile, layers[j+1][i].point, u, top), tint);
            }
        }

        private void face(Vertex a, Vertex b, Vertex c, Vertex d, int tint) {
            var n = new Vector3f(b.point).sub(a.point).cross(new Vector3f(c.point).sub(a.point)).normalize();
            float lit = .78f + n.y*.18f - n.x*.07f + n.z*.04f;
            int color = 0xff000000;
            for (int shift = 0; shift < 24; shift += 8)
                color |= Math.min(255, Math.round(((tint >> shift) & 255) * lit)) << shift;
            faces.add(new Face(a, b, c, d, n, color));
        }

        void draw(MatrixStack.Entry matrix, VertexConsumer out, int light, float dx, float dy, float dz) {
            for (Face f : faces) {
                emit(f.a, f, matrix, out, light, dx, dy, dz);
                emit(f.b, f, matrix, out, light, dx, dy, dz);
                emit(f.c, f, matrix, out, light, dx, dy, dz);
                emit(f.d, f, matrix, out, light, dx, dy, dz);
            }
        }
        private static void emit(Vertex v, Face f, MatrixStack.Entry m, VertexConsumer out, int light, float x, float y, float z) {
            out.vertex(m,v.point.x+x,v.point.y+y,v.point.z+z).color(f.tint).texture(v.u,v.v)
                    .overlay(OverlayTexture.DEFAULT_UV).light(light).normal(m,f.normal.x,f.normal.y,f.normal.z);
        }
    }
}
