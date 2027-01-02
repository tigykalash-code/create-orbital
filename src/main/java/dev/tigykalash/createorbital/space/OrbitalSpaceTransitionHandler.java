package dev.tigykalash.createorbital.space;

import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.tigykalash.createorbital.CreateOrbital;
import dev.tigykalash.createorbital.block.entity.AvionicsModuleBlockEntity;
import dev.tigykalash.createorbital.compat.DimensionalSableBridge;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Vector3d;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;

/** Defers physical dimension changes until Sable has finished its actor tick. */
@EventBusSubscriber(modid=CreateOrbital.MOD_ID)
public final class OrbitalSpaceTransitionHandler {
    private static final int MAX_PER_TICK=2;
    private static final double RETURN_ALTITUDE=OrbitalFlightSimulation.ORBIT_ALTITUDE+64.0D;
    private record Request(UUID id,ResourceKey<Level> source,String body,boolean toDeep) { }
    private static final ConcurrentLinkedQueue<Request> QUEUE=new ConcurrentLinkedQueue<>();
    private static final Set<UUID> PENDING=ConcurrentHashMap.newKeySet();
    private static volatile String status="IDLE";
    private OrbitalSpaceTransitionHandler(){ }
    public static String status(){return status;}

    public static void checkIfNeeded(AvionicsModuleBlockEntity computer,ServerSubLevel subLevel){
        if(computer==null||subLevel==null||subLevel.isRemoved())return;
        Object rawLevel=subLevel.getLevel();
        if(!(rawLevel instanceof ServerLevel source)||source.isClientSide)return;
        boolean deep=source.dimension().equals(OrbitalDimensions.DEEP_SPACE);
        OrbitalFlightSimulation.Phase phase=computer.getFlightPhase();
        String body; boolean toDeep;
        if(!deep){
            boolean orbit=phase==OrbitalFlightSimulation.Phase.LOW_ORBIT
                ||phase==OrbitalFlightSimulation.Phase.TRANSFER
                ||phase==OrbitalFlightSimulation.Phase.ARRIVAL_ORBIT
                ||(phase==OrbitalFlightSimulation.Phase.ASCENT
                   &&computer.getAltitude()>=OrbitalFlightSimulation.ORBIT_ALTITUDE-8.0D);
            if(!orbit)return;
            body=computer.getFlightCurrentBodyId(); toDeep=true;
        }else{
            if(phase!=OrbitalFlightSimulation.Phase.DESCENT||computer.getAltitude()>RETURN_ALTITUDE)return;
            body=computer.getFlightTargetBodyId(); toDeep=false;
        }
        if(!OrbitalCoordinateFrame.supportsSurfaceFrame(body)){status="NO SURFACE FRAME: "+body;return;}
        if(!DimensionalSableBridge.isAvailable()){status="DIMENSIONAL SABLE REQUIRED";return;}
        UUID id=subLevel.getUniqueId();
        if(PENDING.add(id)){
            QUEUE.add(new Request(id,source.dimension(),body,toDeep));
            status=toDeep?"ASCENT TRANSITION QUEUED":"LANDING TRANSITION QUEUED";
        }
    }

    @SubscribeEvent public static void onServerTick(ServerTickEvent.Post event){
        MinecraftServer server=event.getServer();
        for(int i=0;i<MAX_PER_TICK;i++){
            Request r=QUEUE.poll(); if(r==null)return;
            try{perform(server,r);}finally{PENDING.remove(r.id());}
        }
    }

    private static void perform(MinecraftServer server,Request r){
        ServerLevel overworld=server.overworld();
        ServerLevel source=server.getLevel(r.source());
        ServerLevel destination=r.toDeep()?server.getLevel(OrbitalDimensions.DEEP_SPACE):overworld;
        if(source==null||destination==null){status="TRANSITION DIMENSION UNAVAILABLE";return;}
        ServerSubLevelContainer sourceContainer=SubLevelContainer.getContainer(source);
        ServerSubLevelContainer destContainer=SubLevelContainer.getContainer(destination);
        if(sourceContainer==null||destContainer==null){status="SABLE CONTAINER UNAVAILABLE";return;}
        Object rawSub=sourceContainer.getSubLevel(r.id());
        if(!(rawSub instanceof ServerSubLevel sub)||sub.isRemoved()){
            status="SHIP SUBLEVEL NOT FOUND";return;
        }
        AvionicsModuleBlockEntity computer=findComputer(sub);
        if(computer==null||!stillMatches(computer,r)){status="FLIGHT STATE CHANGED";return;}
        var rootHandle=dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(sub);
        Vector3d position=new Vector3d(sub.logicalPose().position());
        if(rootHandle==null||!rootHandle.isValid()||!finite(position)){status="SHIP KINEMATICS INVALID";return;}
        Vector3d velocity=rootHandle.getLinearVelocity(new Vector3d());
        if(!finite(velocity)){status="SHIP VELOCITY INVALID";return;}

        SolarSystemSavedData system=SolarSystemSavedData.get(overworld);
        long time=overworld.getGameTime();
        if(!system.isInitialized()&&r.toDeep())system.initializeIfAbsent(r.body(),position.x,position.z,time);
        if(!system.isInitialized()){status="SOLAR SYSTEM ANCHOR NOT INITIALIZED";return;}

        OrbitalCoordinateFrame.Kinematics converted;
        try{
            converted=r.toDeep()
                ?OrbitalCoordinateFrame.surfaceToDeepSpace(r.body(),position,velocity,system,time)
                :OrbitalCoordinateFrame.deepSpaceToSurface(r.body(),position,velocity,system,time);
        }catch(IllegalArgumentException|IllegalStateException ex){status="COORDINATE FRAME ERROR";return;}

        Vector3d delta=new Vector3d(converted.velocity()).sub(velocity);
        DimensionalSableBridge.WarpResult result=DimensionalSableBridge.warpConnectedShip(sub,destination,converted.position());
        if(!result.succeeded()){status=result.message();return;}

        int synced=0; Vector3d zeroAngular=new Vector3d();
        var snapshots=result.originalVelocities();
        for(UUID id:result.subLevelIds()){
            Object rawMoved=destContainer.getSubLevel(id);
            if(!(rawMoved instanceof ServerSubLevel moved)||moved.isRemoved())continue;
            var h=dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(moved);
            if(h==null||!h.isValid())continue;
            Vector3d current=h.getLinearVelocity(new Vector3d());
            Vector3d original=snapshots.get(id);
            Vector3d desired=original==null?new Vector3d(current).add(delta):new Vector3d(original).add(delta);
            Vector3d correction=desired.sub(current);
            if(finite(correction)){h.addLinearAndAngularVelocity(correction,zeroAngular);synced++;}
        }
        status=r.toDeep()?"INERTIAL FRAME ACTIVE":"PLANETARY SURFACE FRAME ACTIVE";
        if(synced==0)status="SHIP MOVED; VELOCITY SYNC PENDING";
    }

    private static AvionicsModuleBlockEntity findComputer(ServerSubLevel sub){
        for(var actor:sub.getPlot().getBlockEntityActors())
            if(actor instanceof AvionicsModuleBlockEntity c&&c.isComputerModule())return c;
        return null;
    }
    private static boolean stillMatches(AvionicsModuleBlockEntity c,Request r){
        OrbitalFlightSimulation.Phase p=c.getFlightPhase();
        if(r.toDeep())return p==OrbitalFlightSimulation.Phase.LOW_ORBIT
            ||p==OrbitalFlightSimulation.Phase.TRANSFER
            ||p==OrbitalFlightSimulation.Phase.ARRIVAL_ORBIT
            ||p==OrbitalFlightSimulation.Phase.ASCENT;
        return p==OrbitalFlightSimulation.Phase.DESCENT&&r.body().equals(c.getFlightTargetBodyId());
    }
    private static boolean finite(Vector3d v){
        return v!=null&&Double.isFinite(v.x)&&Double.isFinite(v.y)&&Double.isFinite(v.z);
    }
}
