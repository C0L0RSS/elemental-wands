package com.anton.elementalwands.client.renderer;

import com.anton.elementalwands.entity.pyreking.PyreKingIntroTrack;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import software.bernie.geckolib.constant.dataticket.DataTicket;
import software.bernie.geckolib.renderer.base.GeoRenderState;

import java.util.HashMap;
import java.util.Map;

public class PyreKingRenderState extends LivingEntityRenderState implements GeoRenderState {
    private final Map<DataTicket<?>, Object> geckolibData = new HashMap<>();
    /** Which king this is: his fire and chains remember where they were from frame to frame. */
    public int id;
    /** The clip the server has him in, and the thrown sword's real target less the clip's authored one (blocks: right, up, ahead). */
    public String clip = "idle";
    /** The moment of that clip that shows now, in seconds; negative while it is still being blended into. */
    public double clipSeconds;
    public float aimRight, aimUp, aimAhead;
    /** For a clip that carries him: where the clip began less where he is drawn, in the clip's own axes (blocks). */
    public float carryRight, carryUp, carryAhead;
    /** His intro: the scene's tick (-1 when none plays), how much of his own glow shows, and how far up the blade the fire has run. */
    public double intro = -1;
    public float ember = 1, blade = 1;

    /** The eye cores, rising embers and sword tether share one cue, including in clip previews. */
    public double secondsSinceGrasp() {
        if (intro >= 0) return (intro - PyreKingIntroTrack.get().beat("grasp")) / 20;
        if ("throned".equals(clip)) return Double.NEGATIVE_INFINITY;
        if ("awaken".equals(clip)) {
            var track = PyreKingIntroTrack.get();
            return clipSeconds - (track.beat("grasp") - track.beat("awaken")) / 20.0;
        }
        return Double.POSITIVE_INFINITY;
    }

    @Override
    public <D> void addGeckolibData(DataTicket<D> ticket, D data) {
        geckolibData.put(ticket, data);
    }

    @Override
    public boolean hasGeckolibData(DataTicket<?> ticket) {
        return geckolibData.containsKey(ticket);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <D> D getGeckolibData(DataTicket<D> ticket) {
        return (D) geckolibData.get(ticket);
    }

    @Override
    public Map<DataTicket<?>, Object> getDataMap() {
        return geckolibData;
    }
}
