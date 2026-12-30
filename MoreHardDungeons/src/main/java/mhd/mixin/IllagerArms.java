package mhd.mixin;

import mhd.ArmedIllagers;
import net.minecraft.client.model.IllagerModel;
import net.minecraft.world.entity.monster.AbstractIllager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = IllagerModel.class, remap = false)
abstract class IllagerArms {
  @Inject(
      method = {
        "setupAnim(Lnet/minecraft/world/entity/monster/AbstractIllager;FFFFF)V",
        "m_6973_(Lnet/minecraft/world/entity/monster/AbstractIllager;FFFFF)V"
      },
      at = @At("RETURN"))
  private void mhd$uncross(
      AbstractIllager mob,
      float walk,
      float amount,
      float age,
      float yaw,
      float pitch,
      CallbackInfo ci) {
    if (mob.getArmPose() != AbstractIllager.IllagerArmPose.CROSSED || !ArmedIllagers.marked(mob))
      return;
    var root = ((IllagerModel<?>) (Object) this).root();
    root.getChild("arms").visible = false;
    root.getChild("left_arm").visible = true;
    root.getChild("right_arm").visible = true;
    if (mob instanceof net.minecraft.world.entity.monster.Vindicator) {
      // Turn the axe out from the body so the blade can be seen head-on.
      boolean right = mob.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT;
      var arm = root.getChild(right ? "right_arm" : "left_arm");
      arm.xRot = arm.xRot * 0.35f - 0.78f;
      arm.yRot = right ? 0.88f : -0.88f;
    }
  }
}
