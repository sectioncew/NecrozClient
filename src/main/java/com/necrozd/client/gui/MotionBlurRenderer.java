package com.necrozd.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.necrozd.client.NecrozDLCClient;
import com.necrozd.client.core.RenderBudget;
import com.necrozd.client.modules.misc.PanicModule;
import com.necrozd.client.modules.render.MotionBlurModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** Camera reprojection motion blur. Source and history targets never alias. */
public final class MotionBlurRenderer {
    private static final float NEAR_PLANE=0.05F;
    private static final String[] UNIFORMS={"SceneTexture","DepthTexture","HistoryTexture","TexelSize",
            "PrevViewProj","InvViewProj","HistoryValid","BlurStrength","ScreenOriginTop","OriginTop"};
    private static final int[] TEXTURES=new int[3],SAMPLERS=new int[3];
    private static final Matrix4f PROJECTION=new Matrix4f(),VIEW=new Matrix4f(),VIEW_PROJECTION=new Matrix4f();
    private static final Matrix4f INVERSE_VIEW_PROJECTION=new Matrix4f(),PREVIOUS_VIEW_PROJECTION=new Matrix4f();
    private static final Vector3d CAMERA_POSITION=new Vector3d();
    private static final PostPass PASS=new PostPass();
    private static boolean attempted,available,lease,logged;
    private static int texelUniform=-1,previousUniform=-1,inverseUniform=-1;
    private static int historyValidUniform=-1,strengthUniform=-1,screenOriginUniform=-1,originUniform=-1;
    private static int readIndex, lastHistoryWidth, lastHistoryHeight;
    private MotionBlurRenderer(){}
    public static void initialize(){RenderSystem.assertOnRenderThread();ensurePass();}

    public static void render(GameRenderer renderer){
        RenderSystem.assertOnRenderThread();
        if(PanicModule.isPanicking()||!MotionBlurModule.isActive()
                ||RenderBudget.tier()==RenderBudget.QualityTier.LOW||!available)return;
        MinecraftClient client=MinecraftClient.getInstance();
        if(client==null||client.world==null||client.player==null||renderer==null)return;
        Framebuffer main=client.getFramebuffer();
        if(main==null||main.fbo==0||main.getColorAttachment()==0||main.getDepthAttachment()==0)return;
        int width=main.textureWidth,height=main.textureHeight;
        if(width<=0||height<=0)return;
        Camera camera=renderer.getCamera();
        Vec3d cameraPos=camera.getPos();
        CAMERA_POSITION.set(cameraPos.x,cameraPos.y,cameraPos.z);
        long now=System.nanoTime();
        if(!MotionHistory.prepare(now,CAMERA_POSITION,client.world.getRegistryKey(),width,height))return;
        if(!lease)lease=FrameBufferPool.acquire("motion_blur");
        int sourceW=RenderBudget.tier()==RenderBudget.QualityTier.MEDIUM?Math.max(1,width/2):width;
        int sourceH=RenderBudget.tier()==RenderBudget.QualityTier.MEDIUM?Math.max(1,height/2):height;
        if(!lease||!FrameBufferPool.ensure(FrameBufferPool.HISTORY_A,sourceW,sourceH)
                ||!FrameBufferPool.ensure(FrameBufferPool.HISTORY_B,sourceW,sourceH)
                ||!FrameBufferPool.ensure(FrameBufferPool.DEPTH_COPY,width,height))return;
        int targetWidth=FrameBufferPool.width(FrameBufferPool.HISTORY_A);
        int targetHeight=FrameBufferPool.height(FrameBufferPool.HISTORY_A);
        if(targetWidth!=lastHistoryWidth||targetHeight!=lastHistoryHeight){
            MotionHistory.reset();
            readIndex=0;
            lastHistoryWidth=targetWidth;
            lastHistoryHeight=targetHeight;
        }

        float far=Math.max(64.0F,renderer.getFarPlaneDistance());
        PROJECTION.setPerspective((float)Math.toRadians(70.0D),width/(float)height,NEAR_PLANE,far);
        VIEW.rotation(camera.getRotation()).invert().translate((float)-cameraPos.x,(float)-cameraPos.y,(float)-cameraPos.z);
        PROJECTION.mul(VIEW,VIEW_PROJECTION);
        VIEW_PROJECTION.invert(INVERSE_VIEW_PROJECTION);
        boolean historyValid=MotionHistory.hasHistory();
        if(historyValid)MotionHistory.copyPrevious(PREVIOUS_VIEW_PROJECTION);
        else PREVIOUS_VIEW_PROJECTION.set(VIEW_PROJECTION);

        try(GlStateSnapshot ignored=GlStateSnapshot.capture()){
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER,main.fbo);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER,FrameBufferPool.framebuffer(FrameBufferPool.DEPTH_COPY));
            GL30.glBlitFramebuffer(0,0,width,height,0,0,width,height,GL11.GL_DEPTH_BUFFER_BIT,GL11.GL_NEAREST);
        }catch(RuntimeException|LinkageError error){disable("MotionBlur depth copy failed",error);return;}

        int writeIndex=1-readIndex;
        String readName=readIndex==0?FrameBufferPool.HISTORY_A:FrameBufferPool.HISTORY_B;
        String writeName=writeIndex==0?FrameBufferPool.HISTORY_A:FrameBufferPool.HISTORY_B;
        try{
            if(!PASS.begin())return;
            try{
                PASS.set2f(texelUniform,1.0F/FrameBufferPool.width(writeName),1.0F/FrameBufferPool.height(writeName));
                PASS.setMatrix4(previousUniform,PREVIOUS_VIEW_PROJECTION);
                PASS.setMatrix4(inverseUniform,INVERSE_VIEW_PROJECTION);
                PASS.set1f(historyValidUniform,historyValid?1.0F:0.0F);
                PASS.set1f(strengthUniform,MotionBlurModule.strength());
                PASS.set1f(screenOriginUniform,0.0F);
                PASS.set1f(originUniform,0.0F);
                TEXTURES[0]=main.getColorAttachment();
                TEXTURES[1]=FrameBufferPool.texture(FrameBufferPool.DEPTH_COPY);
                TEXTURES[2]=FrameBufferPool.texture(readName);
                if(!PASS.drawBound(FrameBufferPool.framebuffer(writeName),FrameBufferPool.width(writeName),
                        FrameBufferPool.height(writeName),TEXTURES,SAMPLERS,3))
                    throw new IllegalStateException("MotionBlur fullscreen draw rejected");
            }finally{PASS.end();}
            try(GlStateSnapshot ignored=GlStateSnapshot.capture()){
                GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER,FrameBufferPool.framebuffer(writeName));
                GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER,main.fbo);
                GL30.glBlitFramebuffer(0,0,FrameBufferPool.width(writeName),FrameBufferPool.height(writeName),
                        0,0,width,height,GL11.GL_COLOR_BUFFER_BIT,GL11.GL_LINEAR);
            }
            readIndex=writeIndex;
            MotionHistory.capture(VIEW_PROJECTION,camera.getRotation(),CAMERA_POSITION,now,width,height,
                    client.world.getRegistryKey());
        }catch(RuntimeException|LinkageError error){disable("MotionBlur reprojection pass failed",error);}
    }

    private static boolean ensurePass(){
        if(available)return true;
        if(attempted)return false;
        attempted=true;
        try{
            Identifier vertexId=Identifier.of(NecrozDLCClient.MOD_ID,"shaders/motion_blur.vsh");
            Identifier fragmentId=Identifier.of(NecrozDLCClient.MOD_ID,"shaders/motion_blur.fsh");
            String vertex,fragment;
            try(var stream=MinecraftClient.getInstance().getResourceManager().getResource(vertexId)
                    .orElseThrow(()->new IOException("Missing shader "+vertexId)).getInputStream()){
                vertex=new String(stream.readAllBytes(),StandardCharsets.UTF_8);
            }
            try(var stream=MinecraftClient.getInstance().getResourceManager().getResource(fragmentId)
                    .orElseThrow(()->new IOException("Missing shader "+fragmentId)).getInputStream()){
                fragment=new String(stream.readAllBytes(),StandardCharsets.UTF_8);
            }
            if(!PASS.initialize(vertex,fragment,UNIFORMS))return false;
            SAMPLERS[0]=PASS.uniform("SceneTexture");SAMPLERS[1]=PASS.uniform("DepthTexture");
            SAMPLERS[2]=PASS.uniform("HistoryTexture");
            texelUniform=PASS.uniform("TexelSize");previousUniform=PASS.uniform("PrevViewProj");
            inverseUniform=PASS.uniform("InvViewProj");historyValidUniform=PASS.uniform("HistoryValid");
            strengthUniform=PASS.uniform("BlurStrength");screenOriginUniform=PASS.uniform("ScreenOriginTop");
            originUniform=PASS.uniform("OriginTop");available=true;return true;
        }catch(IOException|RuntimeException|LinkageError error){disable("MotionBlur shader initialization failed",error);return false;}
    }
    private static void disable(String message,Throwable error){
        if(!logged){logged=true;NecrozDLCClient.LOGGER.warn(message,error);}
        available=false;attempted=true;PASS.close();MotionHistory.reset();releaseLease();
    }
    private static void releaseLease(){if(lease)FrameBufferPool.release("motion_blur");lease=false;}
    public static void resetHistory(){MotionHistory.reset();readIndex=0;lastHistoryWidth=lastHistoryHeight=0;releaseLease();}
    public static void shutdown(){
        RenderSystem.assertOnRenderThread();PASS.close();attempted=available=logged=false;resetHistory();
    }
}
