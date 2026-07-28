package com.fudgegaming8228.ia.entity;

import com.fudgegaming8228.ia.registry.ModEntityTypes;
import com.fudgegaming8228.ia.winter.WinterEnvironment;
import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.animation.object.PlayState;
import com.geckolib.util.GeckoLibUtil;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;
import org.jspecify.annotations.Nullable;

public final class DireWolf extends TamableAnimal implements GeoEntity {
	public static final byte ACTION_NONE = 0;
	public static final byte ACTION_BARK = 1;
	public static final byte ACTION_SHAKE = 2;

	private static final String ACTION_CONTROLLER = "action";
	private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle1");
	private static final RawAnimation SIT = RawAnimation.begin().thenLoop("idle2");
	private static final RawAnimation LAY = RawAnimation.begin().thenLoop("idle3");
	private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
	private static final RawAnimation RUN = RawAnimation.begin().thenLoop("run");
	private static final RawAnimation BARK = RawAnimation.begin().thenPlay("bark");
	private static final RawAnimation SHAKE = RawAnimation.begin().thenPlay("shake");

	private static final EntityDataAccessor<Boolean> DATA_LAYING =
		SynchedEntityData.defineId(DireWolf.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> DATA_FLEEING =
		SynchedEntityData.defineId(DireWolf.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Byte> DATA_ACTION =
		SynchedEntityData.defineId(DireWolf.class, EntityDataSerializers.BYTE);

	private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);
	private final CautiousPlayerGoal cautiousPlayerGoal = new CautiousPlayerGoal();
	private int actionTicks;
	private int idleTicks;
	private int layDecisionTick;
	private boolean layDecision;
	private boolean idleEpisode;
	private int wetExposureTicks;
	private int wetExposureRequired = 80;
	private boolean shakePending;
	private int shakeCooldownTicks;
	private @Nullable Player forcedThreat;

	public DireWolf(EntityType<? extends DireWolf> type, Level level) {
		super(type, level);
		this.setTame(false, false);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Animal.createAnimalAttributes()
			.add(Attributes.MAX_HEALTH, 16.0)
			.add(Attributes.MOVEMENT_SPEED, 0.3)
			.add(Attributes.ATTACK_DAMAGE, 6.0)
			.add(Attributes.FOLLOW_RANGE, 24.0);
	}

	public static boolean checkSpawnRules(
		EntityType<DireWolf> type,
		LevelAccessor level,
		EntitySpawnReason reason,
		BlockPos pos,
		RandomSource random
	) {
		return level.getBlockState(pos.below()).is(BlockTags.WOLVES_SPAWNABLE_ON)
			&& isBrightEnoughToSpawn(level, pos);
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(0, new FloatGoal(this));
		this.goalSelector.addGoal(1, new SitWhenOrderedToGoal(this));
		this.goalSelector.addGoal(2, this.cautiousPlayerGoal);
		this.goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.2, true));
		this.goalSelector.addGoal(4, new FollowOwnerGoal(this, 1.15, 10.0F, 2.0F));
		this.goalSelector.addGoal(5, new BreedGoal(this, 1.0));
		this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.9));
		this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 10.0F));
		this.goalSelector.addGoal(9, new RandomLookAroundGoal(this));

		this.targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this));
		this.targetSelector.addGoal(2, new OwnerHurtTargetGoal(this));
		this.targetSelector.addGoal(3, new TamedHurtByTargetGoal());
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder entityData) {
		super.defineSynchedData(entityData);
		entityData.define(DATA_LAYING, false);
		entityData.define(DATA_FLEEING, false);
		entityData.define(DATA_ACTION, ACTION_NONE);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putInt("ShakeCooldown", this.shakeCooldownTicks);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		this.shakeCooldownTicks = Math.max(0, input.getIntOr("ShakeCooldown", 0));
		this.setLaying(false);
		this.setFleeing(false);
		this.entityData.set(DATA_ACTION, ACTION_NONE);
	}

	@Override
	public void tick() {
		super.tick();
		if (this.level() instanceof ServerLevel serverLevel && this.isAlive()) {
			this.tickAction();
			this.tickIdlePose();
			this.tickWetness(serverLevel);
		}
	}

	private void tickAction() {
		if (this.actionTicks > 0 && --this.actionTicks == 0) {
			this.entityData.set(DATA_ACTION, ACTION_NONE);
		}
		if (this.shakeCooldownTicks > 0) {
			this.shakeCooldownTicks--;
		}
	}

	private void tickIdlePose() {
		Vec3 movement = this.getDeltaMovement();
		boolean stableIdle = this.onGround()
			&& this.navigation.isDone()
			&& this.getTarget() == null
			&& !this.isOrderedToSit()
			&& !this.isFleeing()
			&& !this.isActing()
			&& movement.horizontalDistanceSqr() <= 0.0004;

		if (!stableIdle) {
			this.idleTicks = 0;
			this.idleEpisode = false;
			this.setLaying(false);
			return;
		}

		if (!this.idleEpisode) {
			this.idleEpisode = true;
			this.idleTicks = 0;
			this.layDecisionTick = 8 + this.random.nextInt(5);
			this.layDecision = DireWolfBehaviorPolicy.shouldLay(this.random.nextFloat());
		}

		this.idleTicks++;
		if (this.idleTicks >= this.layDecisionTick && this.layDecision) {
			this.setLaying(true);
		}
	}

	private void tickWetness(ServerLevel level) {
		boolean customSnowExposure = WinterEnvironment.isAffected(level)
			&& WinterEnvironment.isSnowing(level.getServer())
			&& level.canSeeSky(this.blockPosition().above());
		boolean exposedToWetWeather = this.isInWaterOrRain() || customSnowExposure;

		if (exposedToWetWeather) {
			if (!this.shakePending) {
				this.wetExposureTicks++;
				if (this.wetExposureTicks >= this.wetExposureRequired) {
					this.shakePending = true;
				}
			}
			return;
		}

		if (DireWolfBehaviorPolicy.canStartShake(
			this.shakePending,
			this.onGround(),
			this.isOrderedToSit(),
			this.isFleeing(),
			this.getActionState(),
			this.shakeCooldownTicks
		)) {
			this.setLaying(false);
			this.startAction(ACTION_SHAKE, 23, "shake");
			this.playSound(SoundEvents.WOLF_SHAKE, 0.6F, 0.9F + this.random.nextFloat() * 0.2F);
			this.shakePending = false;
			this.wetExposureTicks = 0;
			this.wetExposureRequired = 80 + this.random.nextInt(41);
			this.shakeCooldownTicks = 300 + this.random.nextInt(301);
		} else if (!this.shakePending) {
			this.wetExposureTicks = 0;
			this.wetExposureRequired = 80 + this.random.nextInt(41);
		}
	}

	private void startAction(byte action, int durationTicks, String triggerName) {
		this.entityData.set(DATA_ACTION, action);
		this.actionTicks = durationTicks;
		this.triggerAnim(ACTION_CONTROLLER, triggerName);
	}

	private void startWarningBark() {
		this.setLaying(false);
		this.navigation.stop();
		this.startAction(ACTION_BARK, 10, "bark");
		this.playSound(this.wolfSounds().ambientSound().value(), 0.8F, 0.85F + this.random.nextFloat() * 0.15F);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		if (!this.isTame() && source.getEntity() instanceof Player player && isEligibleThreat(player)) {
			this.forcedThreat = player;
			this.setTarget(null);
			this.setLaying(false);
			this.cautiousPlayerGoal.requestImmediateThreat(player);
		} else if (this.isTame()) {
			this.setOrderedToSit(false);
		}
		return super.hurtServer(level, source, damage);
	}

	@Override
	public InteractionResult mobInteract(Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (this.isTame()) {
			if (this.isFood(stack) && this.getHealth() < this.getMaxHealth()) {
				this.feed(player, hand, stack, 2.0F, 2.0F);
				return InteractionResult.SUCCESS;
			}

			InteractionResult parentResult = super.mobInteract(player, hand);
			if (!parentResult.consumesAction() && this.isOwnedBy(player)) {
				this.setLaying(false);
				if (this.isActing()) {
					this.stopTriggeredAnim(ACTION_CONTROLLER, null);
					this.entityData.set(DATA_ACTION, ACTION_NONE);
					this.actionTicks = 0;
				}
				this.setOrderedToSit(!this.isOrderedToSit());
				this.jumping = false;
				this.navigation.stop();
				this.setTarget(null);
				return InteractionResult.SUCCESS.withoutItem();
			}
			return parentResult;
		}

		if (stack.is(Items.BONE)) {
			if (!this.level().isClientSide()) {
				stack.consume(1, player);
				if (this.random.nextInt(3) == 0 && !ForgeEventFactory.onAnimalTame(this, player)) {
					this.tame(player);
					this.navigation.stop();
					this.setTarget(null);
					this.setOrderedToSit(true);
					this.setInSittingPose(true);
					this.setFleeing(false);
					this.forcedThreat = null;
					this.level().broadcastEntityEvent(this, (byte)7);
				} else {
					this.level().broadcastEntityEvent(this, (byte)6);
				}
			}
			return this.level().isClientSide() ? InteractionResult.SUCCESS : InteractionResult.SUCCESS_SERVER;
		}

		return super.mobInteract(player, hand);
	}

	@Override
	protected void applyTamingSideEffects() {
		if (this.isTame()) {
			this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(30.0);
			this.setHealth(30.0F);
		} else {
			this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(16.0);
		}
	}

	@Override
	public boolean isFood(ItemStack stack) {
		return stack.is(ItemTags.WOLF_FOOD);
	}

	@Override
	public int getMaxSpawnClusterSize() {
		return 3;
	}

	@Override
	public @Nullable DireWolf getBreedOffspring(ServerLevel level, AgeableMob partner) {
		DireWolf puppy = ModEntityTypes.DIRE_WOLF.get().create(level, EntitySpawnReason.BREEDING);
		if (puppy != null && this.isTame() && partner instanceof DireWolf other && other.isTame()) {
			puppy.setOwnerReference(this.getOwnerReference());
			puppy.setTame(true, true);
		}
		return puppy;
	}

	@Override
	public boolean canMate(Animal partner) {
		return partner != this
			&& this.isTame()
			&& partner instanceof DireWolf other
			&& other.isTame()
			&& !this.isInSittingPose()
			&& !other.isInSittingPose()
			&& this.isInLove()
			&& other.isInLove();
	}

	@Override
	public boolean wantsToAttack(LivingEntity target, LivingEntity owner) {
		if (target instanceof Creeper || target instanceof Ghast || target instanceof ArmorStand) {
			return false;
		}
		if (target instanceof Player playerTarget && owner instanceof Player playerOwner) {
			return playerOwner.canHarmPlayer(playerTarget);
		}
		if (target instanceof AbstractHorse horse && horse.isTamed()) {
			return false;
		}
		return !(target instanceof TamableAnimal animal && animal.isTame());
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return this.wolfSounds().ambientSound().value();
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return this.wolfSounds().hurtSound().value();
	}

	@Override
	protected SoundEvent getDeathSound() {
		return this.wolfSounds().deathSound().value();
	}

	@Override
	protected void playStepSound(BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
		this.playSound(this.wolfSounds().stepSound().value(), 0.15F, 1.0F);
	}

	private net.minecraft.world.entity.animal.wolf.WolfSoundVariant.WolfSoundSet wolfSounds() {
		return SoundEvents.WOLF_SOUNDS
			.get(net.minecraft.world.entity.animal.wolf.WolfSoundVariants.SoundSet.CLASSIC)
			.adultSounds();
	}

	public boolean isLaying() {
		return this.entityData.get(DATA_LAYING);
	}

	private void setLaying(boolean laying) {
		this.entityData.set(DATA_LAYING, laying);
	}

	public boolean isFleeing() {
		return this.entityData.get(DATA_FLEEING);
	}

	private void setFleeing(boolean fleeing) {
		this.entityData.set(DATA_FLEEING, fleeing);
	}

	public byte getActionState() {
		return this.entityData.get(DATA_ACTION);
	}

	public boolean isActing() {
		return this.getActionState() != ACTION_NONE;
	}

	public boolean shouldRunAnimation() {
		Vec3 movement = this.getDeltaMovement();
		if (this.isFleeing() || this.getTarget() != null || movement.horizontalDistanceSqr() > 0.0121) {
			return true;
		}
		LivingEntity owner = this.getOwner();
		return this.isTame() && owner != null && this.distanceToSqr(owner) > 100.0;
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(
			new AnimationController<DireWolf>("movement", 4, test -> {
				DireWolf wolf = test.animatable();
				if (wolf.isOrderedToSit() || wolf.isInSittingPose()) {
					return test.setAndContinue(SIT);
				}
				if (wolf.isLaying()) {
					return test.setAndContinue(LAY);
				}
				if (test.isMoving()) {
					return test.setAndContinue(wolf.shouldRunAnimation() ? RUN : WALK);
				}
				return test.setAndContinue(IDLE);
			}),
			new AnimationController<DireWolf>(ACTION_CONTROLLER, 3, test -> PlayState.STOP)
				.triggerableAnim("bark", BARK)
				.triggerableAnim("shake", SHAKE)
		);
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return this.animationCache;
	}

	private static boolean isEligibleThreat(Player player) {
		return player.isAlive() && !player.isCreative() && !player.isSpectator();
	}

	private final class TamedHurtByTargetGoal extends HurtByTargetGoal {
		private TamedHurtByTargetGoal() {
			super(DireWolf.this);
		}

		@Override
		public boolean canUse() {
			return DireWolf.this.isTame() && super.canUse();
		}
	}

	private final class CautiousPlayerGoal extends Goal {
		private static final double AWARENESS_RANGE = 12.0;
		private static final double FLEE_SPEED = 1.45;
		private static final int REQUIRED_SAFE_TICKS = 8;
		private final Map<UUID, Integer> safeTicks = new HashMap<>();
		private @Nullable Player threat;
		private int warningTicks;
		private int fleeingTicks;
		private int cooldownTicks;
		private boolean immediateThreat;

		private CautiousPlayerGoal() {
			this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.TARGET));
		}

		private void requestImmediateThreat(Player player) {
			this.threat = player;
			this.cooldownTicks = 0;
			this.immediateThreat = true;
			if (this.warningTicks > 0 || DireWolf.this.isFleeing()) {
				DireWolf.this.forcedThreat = null;
				this.warningTicks = 0;
				this.immediateThreat = false;
				DireWolf.this.setFleeing(true);
				this.chooseFleePath();
			}
		}

		@Override
		public boolean canUse() {
			if (DireWolf.this.isTame() || this.cooldownTicks > 0) {
				if (this.cooldownTicks > 0) {
					this.cooldownTicks--;
				}
				return false;
			}

			if (DireWolf.this.forcedThreat != null && isEligibleThreat(DireWolf.this.forcedThreat)) {
				this.threat = DireWolf.this.forcedThreat;
				DireWolf.this.forcedThreat = null;
				this.immediateThreat = true;
				return true;
			}

			List<Player> nearby = DireWolf.this.level().getEntitiesOfClass(
				Player.class,
				DireWolf.this.getBoundingBox().inflate(AWARENESS_RANGE, 4.0, AWARENESS_RANGE),
				player -> isEligibleThreat(player) && DireWolf.this.getSensing().hasLineOfSight(player)
			);
			Set<UUID> seen = new HashSet<>();
			for (Player player : nearby) {
				seen.add(player.getUUID());
				this.updateSafety(player);
			}
			this.safeTicks.keySet().retainAll(seen);

			this.threat = nearby.stream()
				.filter(player -> !this.isContinuouslySafe(player))
				.min(Comparator.comparingDouble(DireWolf.this::distanceToSqr))
				.orElse(null);
			return this.threat != null;
		}

		@Override
		public boolean canContinueToUse() {
			return !DireWolf.this.isTame()
				&& this.threat != null
				&& isEligibleThreat(this.threat)
				&& (this.warningTicks > 0 || DireWolf.this.isFleeing());
		}

		@Override
		public void start() {
			this.fleeingTicks = 0;
			if (this.immediateThreat) {
				this.immediateThreat = false;
				this.warningTicks = 0;
				DireWolf.this.setFleeing(true);
				this.chooseFleePath();
			} else {
				this.warningTicks = 10;
				DireWolf.this.setFleeing(false);
				DireWolf.this.startWarningBark();
			}
		}

		@Override
		public void tick() {
			if (this.threat == null) {
				return;
			}

			this.updateSafety(this.threat);
			if (this.warningTicks > 0) {
				DireWolf.this.navigation.stop();
				DireWolf.this.getLookControl().setLookAt(this.threat, 30.0F, 30.0F);
				if (this.isContinuouslySafe(this.threat)) {
					this.warningTicks = 0;
					this.stopCalmly();
					return;
				}
				if (--this.warningTicks == 0) {
					DireWolf.this.setFleeing(true);
					this.chooseFleePath();
				}
				return;
			}

			if (DireWolf.this.isFleeing()) {
				this.fleeingTicks++;
				if ((DireWolf.this.navigation.isDone() || this.fleeingTicks % 20 == 0)
					&& DireWolf.this.distanceToSqr(this.threat) < 400.0) {
					this.chooseFleePath();
				}
				if (this.fleeingTicks >= 100 || DireWolf.this.distanceToSqr(this.threat) >= 400.0) {
					this.stopCalmly();
				}
			}
		}

		private void chooseFleePath() {
			if (this.threat == null) {
				return;
			}
			for (int attempt = 0; attempt < 6; attempt++) {
				Vec3 destination = DefaultRandomPos.getPosAway(DireWolf.this, 20, 7, this.threat.position());
				if (destination != null
					&& this.threat.distanceToSqr(destination) > this.threat.distanceToSqr(DireWolf.this)
					&& DireWolf.this.navigation.moveTo(destination.x, destination.y, destination.z, FLEE_SPEED)) {
					return;
				}
			}
		}

		private void updateSafety(Player player) {
			boolean safeNow = DireWolfBehaviorPolicy.isSafePlayerMotion(
				player.isCrouching(),
				player.isSprinting(),
				player.isSwimming(),
				player.isPassenger(),
				player.swinging,
				player.onGround(),
				player.fallDistance,
				player.getDeltaMovement().horizontalDistanceSqr(),
				player.getDeltaMovement().y
			);
			this.safeTicks.compute(player.getUUID(), (uuid, count) -> safeNow ? Math.min(REQUIRED_SAFE_TICKS, (count == null ? 0 : count) + 1) : 0);
		}

		private boolean isContinuouslySafe(Player player) {
			return this.safeTicks.getOrDefault(player.getUUID(), 0) >= REQUIRED_SAFE_TICKS;
		}

		private void stopCalmly() {
			DireWolf.this.setFleeing(false);
			DireWolf.this.navigation.stop();
			this.cooldownTicks = 80 + DireWolf.this.random.nextInt(41);
			this.warningTicks = 0;
			this.fleeingTicks = 0;
		}

		@Override
		public void stop() {
			DireWolf.this.setFleeing(false);
			this.warningTicks = 0;
			this.fleeingTicks = 0;
			this.threat = null;
			this.immediateThreat = false;
		}
	}
}
