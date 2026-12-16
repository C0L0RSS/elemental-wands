package com.anton.elementalwands.church;

import com.anton.elementalwands.summit.StormAerie;
import com.anton.elementalwands.summit.StormAerieLayout;
import com.anton.elementalwands.world.StructureArrival;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.Optional;
import java.util.regex.Pattern;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.registry.*;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.*;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.*;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.*;
import net.minecraft.world.gen.structure.Structure;

/** Checks vanilla locate results and follows each teleport link with a villager that must land unhurt. */
public final class GuardianChurchLocateSmokeMod implements ModInitializer {
    private record Trial(String name,VillagerEntity body,BlockPos arrival,VillagerEntity old) {}
    private final ArrayList<Trial> trials=new ArrayList<>();
    private String report;
    private int ticks;
    private ServerCommandSource source;
    private final ArrayList<Text> texts=new ArrayList<>();
    public void onInitialize() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            try { tick(server); }
            catch(Throwable e) {
                e.printStackTrace();
                try {Files.writeString(Path.of("LOCATE_FAILED.txt"),e.toString());}catch(Exception ignored){}
                GuardianChurchLocator.cancel();server.stop(false);
            }
        });
    }
    private void tick(MinecraftServer server) throws Exception {
        var world = server.getOverworld();
        if (++ticks == 25) {
            report = "LOCATE PASSED seed=" + world.getSeed();
            source=server.getCommandSource().withPosition(new Vec3d(0,80,0)).withOutput(new CommandOutput() {
                public void sendMessage(Text text) {texts.add(text);System.out.println("LOCATE FEEDBACK: "+text.getString());}
                public boolean shouldReceiveFeedback(){return true;}
                public boolean shouldTrackOutput(){return true;}
                public boolean shouldBroadcastConsoleToOps(){return false;}
            });
            world.getChunk(0,0);
            world.setChunkForced(0,0,true);
            var commands = server.getCommandManager().getDispatcher();
            commands.execute("ew guardian church locate", source);
            check(GuardianChurchLocator.searching() && texts.getLast().getString().contains("church cancel"),
                    "The separate /ew command did not announce its background search");
            commands.execute("ew guardian church cancel", source);
            check(!GuardianChurchLocator.searching(), "Cancellation retained the /ew search");
        }
        if (ticks == 30) {
            var church = vanilla(server,world,"church","guardian_church");
            if (world.getSeed() == 12345L) {
                check(church.equals(new BlockPos(-655,94,816)), "Church site or entrance changed: "+church);
            }
            check(church.equals(locate(server, "#elementalwands:guardian_church")), "Church tag and ID disagree");
        }
        if (ticks == 35) vanilla(server,world,"graveyard","hollow_graveyard");
        if (ticks == 40) {
            var aerie=vanilla(server,world,"aerie","storm_aerie");
            // Where the Roc sets players back down: the stand point of the gong actually built there.
            check(Direction.Type.HORIZONTAL.stream().map(d -> StormAerie.gong(world,aerie.offset(d,StormAerieLayout.STAND[0]).up(StormAerieLayout.GONG_UP)))
                    .anyMatch(g -> g!=null && StormAerie.cell(g,StormAerieLayout.STAND).equals(aerie)),"The aerie arrival "+aerie+" is not its gong's stand point");
        }
        if (ticks == 100) finishTrials(server);
    }

    private BlockPos locate(MinecraftServer server, String target) throws Exception {
        int before = texts.size();
        long start = System.nanoTime();
        int distance = server.getCommandManager().getDispatcher().execute("locate structure " + target, source);
        long millis = (System.nanoTime() - start) / 1_000_000;
        check(!GuardianChurchLocator.searching() && texts.size() == before + 1, target + " did not return one synchronous result");
        Text result = texts.getLast();
        check(result.getContent() instanceof TranslatableTextContent line && line.getKey().equals("commands.locate.structure.success")
                && line.getArgs().length == 3 && Integer.valueOf(distance).equals(line.getArgs()[2]),
                target + " did not return the displayed distance: " + result.getString());
        var found = Pattern.compile("\\[(-?\\d+), (-?\\d+), (-?\\d+)]").matcher(result.getString());
        check(found.find(), target + " reported no coordinates: " + result.getString());
        var arrival = new BlockPos(Integer.parseInt(found.group(1)), Integer.parseInt(found.group(2)), Integer.parseInt(found.group(3)));
        check(distance == MathHelper.floor(MathHelper.sqrt((float) BlockPos.ofFloored(source.getPosition()).getSquaredDistance(arrival))),
                target + " reported the wrong distance");
        report += " " + target + "=" + arrival.toShortString() + " (" + millis + " ms)";
        return arrival;
    }

    private BlockPos vanilla(MinecraftServer server,ServerWorld world,String name,String path) throws Exception {
        var id=Identifier.of("elementalwands",path);
        var arrival=locate(server,id.toString());
        var structure=structure(world,id);
        var located=world.locateStructure(net.minecraft.registry.tag.TagKey.of(RegistryKeys.STRUCTURE,id),new BlockPos(0,80,0),100,false);
        check(located!=null && arrival.equals(StructureArrival.find(world,structure,located)),"The "+name+" locate did not report its arrival: "+arrival);
        standing(world,structure,located,arrival);
        trial(server,world,name,texts.getLast(),arrival);
        return arrival;
    }
    /** Clicks the result's link for a villager; a second one drops in where the old "~" link left the fixture's player (y 80). */
    private void trial(MinecraftServer server,ServerWorld world,String name,Text result,BlockPos arrival) throws Exception {
        Style coordinates = result.visit((style,part) -> style.getClickEvent() instanceof ClickEvent.SuggestCommand
                ? Optional.of(style) : Optional.<Style>empty(), Style.EMPTY).orElseThrow(() -> new AssertionError("No teleport link: "+result.getString()));
        check(TextColor.fromFormatting(Formatting.GREEN).equals(coordinates.getColor()) && !coordinates.isUnderlined()
                && coordinates.getHoverEvent() instanceof HoverEvent.ShowText hover
                && hover.value().equals(Text.translatable("chat.coordinates.tooltip")), name + " has nonstandard coordinate styling");
        String link = ((ClickEvent.SuggestCommand) coordinates.getClickEvent()).command();
        check(link.equals("/tp @s "+arrival.getX()+" "+arrival.getY()+" "+arrival.getZ()),"The "+name+" link does not lead to its arrival: "+link);
        world.setChunkForced(arrival.getX()>>4,arrival.getZ()>>4,true);
        var body=standIn(world,8.5,world.getTopY(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING,8,8),8.5);
        int moved=server.getCommandManager().getDispatcher().execute(link.substring(1),server.getCommandSource().withEntity(body).withSilent());
        check(moved==1,"The "+name+" link moved nobody");
        trials.add(new Trial(name,body,arrival,standIn(world,arrival.getX()+.5,80,arrival.getZ()+.5)));
        System.out.println("LOCATE LINK CLICKED: "+name+" "+link);
    }
    /** Keeps its AI, since a mob without one does not fall, but cannot walk off the spot. */
    private static VillagerEntity standIn(ServerWorld world,double x,double y,double z) {
        var body=new VillagerEntity(EntityType.VILLAGER,world);
        body.setPosition(x,y,z);
        body.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED).setBaseValue(0);
        check(world.spawnEntity(body),"Stand-in did not spawn");
        return body;
    }
    private void finishTrials(MinecraftServer server) throws Exception {
        for(var t:trials) {
            var b=t.body();var o=t.old();
            System.out.println("LOCATE OLD LINK (~ at y 80): "+t.name()+" ended at "+o.getBlockPos().toShortString()+" health "+o.getHealth()+"/"+o.getMaxHealth()
                    +(o.isInsideWall()?" inside a wall":"")+(o.getRecentDamageSource()!=null?" hurt by "+o.getRecentDamageSource().getName():"")+(o.isAlive()?"":" dead"));
            check(b.isAlive() && b.getHealth()==b.getMaxHealth(),"The "+t.name()+" link hurt its villager: "+b.getHealth()+" from "+b.getRecentDamageSource());
            check(!b.isInsideWall(),"The "+t.name()+" link left its villager inside a wall");
            check(b.isOnGround() && b.getBlockPos().equals(t.arrival()),"The "+t.name()+" villager did not stand at "+t.arrival()+": "+b.getBlockPos()+" onGround="+b.isOnGround());
            System.out.println("LOCATE LINK LANDED: "+t.name()+" villager standing unhurt at "+b.getBlockPos().toShortString()+" after 3 s");
        }
        report+=" links landed unhurt";
        Files.writeString(Path.of("LOCATE_PASSED.txt"),report+"\n");System.out.println(report);server.stop(false);
    }
    private static RegistryEntry<Structure> structure(ServerWorld world,Identifier id) {
        return world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE).getOrThrow(RegistryKey.of(RegistryKeys.STRUCTURE,id));
    }
    /** Builds the arrival's terrain and requires a clear two-block gap on a solid floor, at the height reported before it existed. */
    private static void standing(ServerWorld world,RegistryEntry<Structure> structure,BlockPos located,BlockPos arrival) {
        world.getChunk(arrival);
        for(var p:new BlockPos[]{arrival,arrival.up()})
            check(world.getBlockState(p).getCollisionShape(world,p).isEmpty() && world.getFluidState(p).isEmpty(),"Arrival "+arrival+" is blocked by "+world.getBlockState(p));
        check(world.getBlockState(arrival.down()).isSideSolidFullSquare(world,arrival.down(),Direction.UP),"Arrival "+arrival+" has no floor: "+world.getBlockState(arrival.down()));
        check(arrival.equals(StructureArrival.find(world,structure,located)),"Built ground disagrees with the template arrival "+arrival);
        System.out.println("LOCATE ARRIVAL STANDS: "+structure.getIdAsString()+" "+arrival.toShortString()+" on "+world.getBlockState(arrival.down()));
    }
    private static void check(boolean condition,String message){if(!condition)throw new AssertionError(message);}
}
