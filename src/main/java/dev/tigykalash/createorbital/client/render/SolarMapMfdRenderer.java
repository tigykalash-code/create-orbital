package dev.tigykalash.createorbital.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.tigykalash.createorbital.block.entity.AvionicsModuleBlockEntity;
import dev.tigykalash.createorbital.space.CelestialSystem;
import dev.tigykalash.createorbital.space.OrbitalFlightSimulation;
import dev.tigykalash.createorbital.space.OrbitalMechanicsSimulation;
import dev.tigykalash.createorbital.space.OrbitalNavigationSimulation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** KSP-inspired vector map displayed on the existing Solar Map MFD page. */
public final class SolarMapMfdRenderer {
    private static final float LEFT=3, TOP=7, WIDTH=104, HEIGHT=48;
    private static final int SEGMENTS=36;
    private static long cachedTick=Long.MIN_VALUE;
    private static String cachedBody="";
    private static int cachedZoom=-1;
    private static List<Line> cachedOrbit=List.of();
    private record Point(float x,float y) { }
    private record Line(float x0,float y0,float x1,float y1,int color) { }
    private SolarMapMfdRenderer() { }

    public static void render(AvionicsModuleBlockEntity.SolarMapRenderData data,
                              PoseStack stack,MultiBufferSource buffers) {
        if(data==null)return;
        stack.pushPose();
        try {
            stack.translate(0.105D,0.815D,0.004D);
            stack.scale(0.0066F,-0.0066F,0.0066F);
            drawText(stack,buffers,"SOLAR NAV // "+CelestialSystem.solarMapZoomLabel(data.zoomLevel()),
                    0,0,0xFF62E6E0);
            drawFrame(stack,buffers);
            CelestialSystem.Body selected=CelestialSystem.findBody(data.selectedBodyId())
                    .orElse(CelestialSystem.findBody("terra").orElseThrow());
            CelestialSystem.Position focus=focus(selected,data);
            double radius=23_000.0D/(1<<CelestialSystem.clampSolarMapZoom(data.zoomLevel()));
            for(Line line:orbits(data,selected))drawLine(stack,buffers,line.x0(),line.y0(),line.x1(),line.y1(),0.012F,line.color());
            drawTransfer(data,focus,radius,stack,buffers);
            drawBodies(data,selected,focus,radius,stack,buffers);
            drawShip(data,focus,radius,stack,buffers);
            drawLocalOrbitInset(data,stack,buffers);
            drawText(stack,buffers,"DEST "+selected.nameRu().toUpperCase(Locale.ROOT),0,59,0xFFFFC36B);
            drawText(stack,buffers,data.phase()==OrbitalFlightSimulation.Phase.TRANSFER?"TRANSFER ACTIVE":
                    data.shipPosition()==null?"NO SHIP TELEMETRY":"SHIP TRACKED",0,68,
                    data.shipPosition()==null?0xFFFFB45C:0xFF7CFF9B);
            drawText(stack,buffers,"SHIFT+RCLICK: ZOOM",67,68,0xFF9CB4C4);
        } finally { stack.popPose(); }
    }

    private static CelestialSystem.Position focus(CelestialSystem.Body body,
            AvionicsModuleBlockEntity.SolarMapRenderData data) {
        return data.zoomLevel()==0?new CelestialSystem.Position(0,0,0):CelestialSystem.positionAt(body.id(),data.gameTime());
    }

    private static void drawFrame(PoseStack stack,MultiBufferSource buffers) {
        int grid=0x704F8290,frame=0xFF62E6E0;
        float r=LEFT+WIDTH,b=TOP+HEIGHT,cx=LEFT+WIDTH*0.5F,cy=TOP+HEIGHT*0.5F;
        drawLine(stack,buffers,LEFT,TOP,r,TOP,0.01F,frame);
        drawLine(stack,buffers,r,TOP,r,b,0.01F,frame);
        drawLine(stack,buffers,r,b,LEFT,b,0.01F,frame);
        drawLine(stack,buffers,LEFT,b,LEFT,TOP,0.01F,frame);
        drawLine(stack,buffers,cx,TOP,cx,b,0.006F,grid);
        drawLine(stack,buffers,LEFT,cy,r,cy,0.006F,grid);
    }

    private static List<Line> orbits(AvionicsModuleBlockEntity.SolarMapRenderData data,
                                     CelestialSystem.Body selected) {
        long bucket=Math.floorDiv(data.gameTime(),4L);
        if(bucket==cachedTick&&cachedBody.equals(selected.id())&&cachedZoom==data.zoomLevel())return cachedOrbit;
        List<Line> result=new ArrayList<>();
        String localParent=selected.parentId()==null?selected.id():selected.parentId();
        CelestialSystem.Position f=focus(selected,data);
        double radius=23_000.0D/(1<<CelestialSystem.clampSolarMapZoom(data.zoomLevel()));
        long tick=bucket*4L;
        for(CelestialSystem.Body body:CelestialSystem.BODIES) {
            if(body.isStar()||body.orbitalPeriodTicks()<=0L)continue;
            boolean show=data.zoomLevel()==0?"sol".equals(body.parentId()):
                    selected.id().equals(body.parentId())||localParent.equals(body.parentId());
            if(!show)continue;
            Point previous=null;
            for(int i=0;i<=SEGMENTS;i++) {
                long t=tick+Math.round(body.orbitalPeriodTicks()*(i/(double)SEGMENTS));
                Point next=project(CelestialSystem.positionAt(body.id(),t),f,radius);
                if(previous!=null&&visible(previous)&&visible(next))
                    result.add(new Line(previous.x(),previous.y(),next.x(),next.y(),0x805A91A5));
                previous=next;
            }
        }
        cachedTick=bucket;cachedBody=selected.id();cachedZoom=data.zoomLevel();cachedOrbit=List.copyOf(result);
        return cachedOrbit;
    }

    private static void drawBodies(AvionicsModuleBlockEntity.SolarMapRenderData data,
            CelestialSystem.Body selected,CelestialSystem.Position focus,double radius,
            PoseStack stack,MultiBufferSource buffers) {
        for(CelestialSystem.Body body:CelestialSystem.BODIES) {
            boolean show;
            if(data.zoomLevel()==0)show=body.isStar()||"sol".equals(body.parentId());
            else {
                String parent=selected.parentId()==null?selected.id():selected.parentId();
                show=body.id().equals(selected.id())||body.isStar()||selected.id().equals(body.parentId())
                        ||parent.equals(body.parentId())||body.id().equals(selected.parentId());
            }
            if(!show)continue;
            Point p=project(CelestialSystem.positionAt(body.id(),data.gameTime()),focus,radius);
            if(!visible(p))continue;
            int color=body.isStar()?0xFFFFD56A:switch(body.type()) {
                case "HABITABLE"->0xFF5ED4AA; case "DESERT"->0xFFD77A56;
                case "GAS_GIANT","RINGED_GIANT"->0xFFE7B06E; case "ICE_GIANT"->0xFF75C9EE;
                case "MOON","ASTEROID"->0xFFB7C1CA; default->0xFF91A5B5;
            };
            float size=body.isStar()?3.0F:body.type().contains("GIANT")?2.7F:
                    body.type().equals("MOON")?1.25F:1.9F;
            circle(stack,buffers,p.x(),p.y(),size,body.isStar()?24:16,color);
            if(body.id().equals(selected.id()))circle(stack,buffers,p.x(),p.y(),size+2,20,0xFFFFC36B);
            if(body.id().equals(selected.id())||body.id().equals(data.currentBodyId()))
                drawText(stack,buffers,body.id().substring(0,Math.min(3,body.id().length())).toUpperCase(Locale.ROOT),
                        p.x()+size+2,p.y()-2,color);
        }
    }

    private static void drawShip(AvionicsModuleBlockEntity.SolarMapRenderData data,
            CelestialSystem.Position focus,double radius,PoseStack stack,MultiBufferSource buffers) {
        if(data.shipPosition()==null||!data.shipPosition().isFinite())return;
        Point p=project(data.shipPosition(),focus,radius);if(!visible(p))return;
        int color=0xFF62E6E0;
        drawLine(stack,buffers,p.x(),p.y()-3.5F,p.x()+3,p.y(),0.02F,color);
        drawLine(stack,buffers,p.x()+3,p.y(),p.x(),p.y()+3.5F,0.02F,color);
        drawLine(stack,buffers,p.x(),p.y()+3.5F,p.x()-3,p.y(),0.02F,color);
        drawLine(stack,buffers,p.x()-3,p.y(),p.x(),p.y()-3.5F,0.02F,color);
    }

    private static void drawTransfer(AvionicsModuleBlockEntity.SolarMapRenderData data,
            CelestialSystem.Position focus,double radius,PoseStack stack,MultiBufferSource buffers) {
        if(data.currentBodyId().equals(data.targetBodyId()))return;
        OrbitalNavigationSimulation.TransferPlan plan=OrbitalNavigationSimulation.planTransfer(
                data.currentBodyId(),data.targetBodyId(),data.gameTime());
        if(!plan.valid()||(data.phase()!=OrbitalFlightSimulation.Phase.TRANSFER&&!plan.windowOpen()))return;
        CelestialSystem.Position start=CelestialSystem.positionAt(data.currentBodyId(),data.gameTime());
        CelestialSystem.Position end=CelestialSystem.positionAt(data.targetBodyId(),
                data.gameTime()+Math.max(1L,plan.flightTicks()));
        List<Point> path=new ArrayList<>();
        if(plan.localRoute()) {
            double dx=end.x()-start.x(),dz=end.z()-start.z(),d=Math.max(1,Math.hypot(dx,dz));
            double cx=(start.x()+end.x())*0.5-dz/d*d*0.28,cz=(start.z()+end.z())*0.5+dx/d*d*0.28;
            for(int i=0;i<=32;i++){double t=i/32.0,u=1-t;
                path.add(project(new CelestialSystem.Position(u*u*start.x()+2*u*t*cx+t*t*end.x(),0,
                        u*u*start.z()+2*u*t*cz+t*t*end.z()),focus,radius));}
        } else {
            CelestialSystem.Position sol=CelestialSystem.positionAt("sol",data.gameTime());
            double sx=start.x()-sol.x(),sz=start.z()-sol.z(),r1=Math.hypot(sx,sz),
                    r2=Math.hypot(end.x()-sol.x(),end.z()-sol.z());
            if(r1<=1||r2<=1)return;
            double a=(r1+r2)*0.5,e=Math.abs(r2-r1)/(r1+r2),p=a*(1-e*e);
            double theta=Math.atan2(sz,sx);
            CelestialSystem.Position before=CelestialSystem.positionAt("terra",data.gameTime()-4),
                    after=CelestialSystem.positionAt("terra",data.gameTime()+4);
            double cross=sx*(after.z()-before.z())-sz*(after.x()-before.x());
            double dir=cross>=0?1:-1,nu0=r2>r1?0:Math.PI;
            for(int i=0;i<=48;i++){double nu=nu0+Math.PI*i/48.0,orb=p/(1+e*Math.cos(nu)),angle=theta+dir*(nu-nu0);
                path.add(project(new CelestialSystem.Position(sol.x()+orb*Math.cos(angle),0,sol.z()+orb*Math.sin(angle)),focus,radius));}
        }
        for(int i=0;i<path.size()-1;i+=2){Point a=path.get(i),b=path.get(i+1);
            if(visible(a)&&visible(b))drawLine(stack,buffers,a.x(),a.y(),b.x(),b.y(),0.03F,0xFFFFB45C);}
        Point dep=project(start,focus,radius),arr=project(end,focus,radius);
        if(visible(dep))circle(stack,buffers,dep.x(),dep.y(),3.2F,16,0xFFFFB45C);
        if(visible(arr))circle(stack,buffers,arr.x(),arr.y(),3.2F,16,0xFFFFB45C);
    }

    private static void drawLocalOrbitInset(AvionicsModuleBlockEntity.SolarMapRenderData data,
                                             PoseStack stack, MultiBufferSource buffers) {
        OrbitalMechanicsSimulation.OrbitElements orbit = data.orbitElements();
        OrbitalNavigationSimulation.ManeuverNodes nodes = data.maneuverNodes();
        if (orbit == null || !orbit.bound() || !orbit.isFinite()) return;
        float left=72.0F, top=10.0F, width=33.0F, height=38.0F;
        int frame=0xFF62E6E0;
        drawLine(stack,buffers,left,top,left+width,top,0.012F,frame);
        drawLine(stack,buffers,left+width,top,left+width,top+height,0.012F,frame);
        drawLine(stack,buffers,left+width,top+height,left,top+height,0.012F,frame);
        drawLine(stack,buffers,left,top+height,left,top,0.012F,frame);
        drawText(stack,buffers,"CRAFT ORBIT",left+2.0F,top+2.0F,0xFFB6D1DB);
        float cx=left+width*0.5F,cy=top+21.0F;
        double a=orbit.semiMajorAxis(),e=orbit.eccentricity();
        double max=Math.max(1.0D,a*(1.0D+e)),scale=11.5D/max;
        double arg=Math.toRadians(orbit.argumentOfPeriapsisDegrees());
        Point previous=null;
        for(int i=0;i<=64;i++){
            double nu=Math.PI*2.0D*i/64.0D;
            double radius=a*(1.0D-e*e)/(1.0D+e*Math.cos(nu));
            double u=arg+nu;
            Point point=new Point(cx+(float)(Math.cos(u)*radius*scale),
                    cy-(float)(Math.sin(u)*radius*scale));
            if(previous!=null)drawLine(stack,buffers,previous.x(),previous.y(),
                    point.x(),point.y(),0.016F,0xFF6D9FB5);
            previous=point;
        }
        circle(stack,buffers,cx,cy,1.0F,12,0xFFFFD56A);
        drawLine(stack,buffers,cx-13.0F,cy,cx+13.0F,cy,0.006F,0xAA5C8190);
        if(nodes!=null&&nodes.valid()){
            drawNodeMarker(stack,buffers,cx,cy,scale,a,e,arg,
                    Math.toRadians(nodes.ascending().trueAnomalyDegrees()),"AN",0xFFFFB45C);
            drawNodeMarker(stack,buffers,cx,cy,scale,a,e,arg,
                    Math.toRadians(nodes.descending().trueAnomalyDegrees()),"DN",0xFF8BC8FF);
            drawText(stack,buffers,"AN "+duration(nodes.ascending().timeToNodeTicks()),
                    left+2.0F,top+31.0F,0xFFFFB45C);
            drawText(stack,buffers,"DN "+duration(nodes.descending().timeToNodeTicks()),
                    left+17.0F,top+31.0F,0xFF8BC8FF);
        } else drawText(stack,buffers,"AN / DN --",left+2.0F,top+31.0F,0xFF9CB4C4);
        double nu=Math.toRadians(orbit.trueAnomalyDegrees());
        double radius=a*(1.0D-e*e)/(1.0D+e*Math.cos(nu));
        double u=arg+nu;
        float sx=cx+(float)(Math.cos(u)*radius*scale);
        float sy=cy-(float)(Math.sin(u)*radius*scale);
        circle(stack,buffers,sx,sy,1.8F,12,0xFF62E6E0);
        drawText(stack,buffers,String.format(Locale.ROOT,"INC %.0f",orbit.inclinationDegrees()),
                left+2.0F,top+24.0F,0xFFE4F7F4);
    }

    private static void drawNodeMarker(PoseStack stack,MultiBufferSource buffers,
            float cx,float cy,double scale,double a,double e,double arg,double nu,String label,int color){
        double radius=a*(1.0D-e*e)/(1.0D+e*Math.cos(nu));
        double u=arg+nu;
        float x=cx+(float)(Math.cos(u)*radius*scale);
        float y=cy-(float)(Math.sin(u)*radius*scale);
        circle(stack,buffers,x,y,2.1F,10,color);
        drawText(stack,buffers,label,x-2.0F,y-4.0F,color);
    }

    private static String duration(long ticks){
        long seconds=Math.max(0L,(ticks+19L)/20L);
        if(seconds<60L)return seconds+"s";
        long minutes=(seconds+59L)/60L;
        if(minutes<60L)return minutes+"m";
        return minutes/60L+"h"+(minutes%60L>0?minutes%60L+"m":"");
    }
    private static Point project(CelestialSystem.Position p,CelestialSystem.Position focus,double radius) {
        float cx=LEFT+WIDTH*0.5F,cy=TOP+HEIGHT*0.5F;
        return new Point(cx+(float)((p.x()-focus.x())/radius)*(WIDTH*0.5F-2),
                cy+(float)((p.z()-focus.z())/radius)*(HEIGHT*0.5F-2));
    }
    private static boolean visible(Point p) {
        return p.x()>=LEFT-1&&p.x()<=LEFT+WIDTH+1&&p.y()>=TOP-1&&p.y()<=TOP+HEIGHT+1;
    }
    private static void circle(PoseStack stack,MultiBufferSource buffers,float x,float y,float radius,int n,int color) {
        for(int i=0;i<n;i++){double a=2*Math.PI*i/n,b=2*Math.PI*(i+1)/n;
            drawLine(stack,buffers,x+(float)Math.cos(a)*radius,y+(float)Math.sin(a)*radius,
                    x+(float)Math.cos(b)*radius,y+(float)Math.sin(b)*radius,0.02F,color);}
    }
    private static void drawLine(PoseStack stack,MultiBufferSource buffers,float x0,float y0,float x1,float y1,float z,int color) {
        VertexConsumer v=buffers.getBuffer(RenderType.lines());PoseStack.Pose pose=stack.last();
        v.addVertex(pose,x0,y0,z).setColor((color>>16)&255,(color>>8)&255,color&255,(color>>>24)&255).setNormal(pose,0,0,-1);
        v.addVertex(pose,x1,y1,z).setColor((color>>16)&255,(color>>8)&255,color&255,(color>>>24)&255).setNormal(pose,0,0,-1);
    }
    private static void drawText(PoseStack stack,MultiBufferSource buffers,String text,float x,float y,int color) {
        Minecraft.getInstance().font.drawInBatch(text,x,y,color,false,stack.last().pose(),buffers,
                net.minecraft.client.gui.Font.DisplayMode.NORMAL,0,0x00F000F0);
    }
}
