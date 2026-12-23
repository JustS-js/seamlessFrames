package net.just_s.sframes.mixin;
import net.minecraft.network.syncher.SynchedEntityData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(SynchedEntityData.class)
public interface AccessDataTrackerEntries {
    @Accessor
    public SynchedEntityData.DataItem<?>[] getItemsById();
}
