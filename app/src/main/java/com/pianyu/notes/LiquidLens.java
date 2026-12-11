package com.pianyu.notes;
import android.graphics.*;
/** API 33+ only. Samples a bitmap of the real reading content, never text or controls in the dock. */
@android.annotation.TargetApi(33)
final class LiquidLens {
    static final String PROGRAM="""
        uniform shader scene;
        uniform float4 lens;
        uniform float density;
        uniform float radius;
        uniform float2 touch;
        uniform float strength;
        uniform float band;
        uniform float displacement;
        uniform float maxLight;
        float sdf(float2 p) {
            float2 q=abs(p-lens.xy)-lens.zw+radius;
            return length(max(q,float2(0.0)))+min(max(q.x,q.y),0.0)-radius;
        }
        half3 frost(float2 p,float r) {
            half3 c=scene.eval(p).rgb*0.24;
            c+=(scene.eval(p+float2(r,0.0)).rgb+scene.eval(p-float2(r,0.0)).rgb+scene.eval(p+float2(0.0,r)).rgb+scene.eval(p-float2(0.0,r)).rgb)*0.13;
            c+=(scene.eval(p+float2(r,r)*0.707).rgb+scene.eval(p+float2(r,-r)*0.707).rgb+scene.eval(p+float2(-r,r)*0.707).rgb+scene.eval(p-float2(r,r)*0.707).rgb)*0.06;
            return c;
        }
        half4 main(float2 p) {
            if(lens.z<=0.0 || lens.w<=0.0) return half4(0.0);
            float d=sdf(p);
            float mask=1.0-smoothstep(-0.65*density,0.65*density,d);
            if(mask<=0.0) return half4(0.0);
            float2 n=float2(sdf(p+float2(1.0,0.0))-sdf(p-float2(1.0,0.0)),sdf(p+float2(0.0,1.0))-sdf(p-float2(0.0,1.0)));
            n=n/max(length(n),0.001);
            float e=1.0-clamp(abs(d)/(band*density),0.0,1.0);
            float2 warped=p-n*(displacement*density*e*e);
            half3 body=mix(frost(warped,12.0*density),half3(0.995,0.995,0.985),0.68);
            half3 edge=mix(scene.eval(warped).rgb,body,0.57);
            body=mix(body,edge,e*0.68);
            float2 lightDir=normalize(float2(-0.35,-1.0));
            float spec=max(0.0,dot(n,lightDir))*e*e*maxLight;
            float glow=exp(-length(p-touch)/max(1.0,48.0*density))*strength*maxLight;
            body=mix(body,half3(1.0),clamp(spec+glow,0.0,0.18));
            return half4(body*mask,mask);
        }
        """;
    private final RuntimeShader shader=new RuntimeShader(PROGRAM);
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Matrix matrix=new Matrix();
    private Bitmap last;private int oldW,oldH,oldPad;
    void draw(Canvas canvas,Bitmap bitmap,int w,int h,int pad,Rect rect,float density,float x,float y,float strength){
        if(last!=bitmap||w!=oldW||h!=oldH||pad!=oldPad){BitmapShader src=new BitmapShader(bitmap,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP);matrix.setScale((float)w/bitmap.getWidth(),(float)(h+2*pad)/bitmap.getHeight());matrix.postTranslate(0,-pad);src.setLocalMatrix(matrix);shader.setInputShader("scene",src);last=bitmap;oldW=w;oldH=h;oldPad=pad;}
        shader.setFloatUniform("density",density);shader.setFloatUniform("band",LiquidRules.LENS_BAND);shader.setFloatUniform("displacement",LiquidRules.LENS_SHIFT);shader.setFloatUniform("maxLight",LiquidRules.MAX_LIGHT);
        shader.setFloatUniform("lens",rect.exactCenterX(),rect.exactCenterY(),rect.width()/2f,rect.height()/2f);
        shader.setFloatUniform("radius",LiquidRules.radius(rect.width(),rect.height(),DesignTokens.CAPSULE*density));
        shader.setFloatUniform("touch",x,y);shader.setFloatUniform("strength",strength);
        paint.setShader(shader);canvas.drawRect(0,0,w,h,paint);
    }
}
