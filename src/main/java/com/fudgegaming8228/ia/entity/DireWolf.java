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
import net.minecraft.core.Direction;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PlayerRideableJumping;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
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
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;
import org.jspecify.annotations.Nullable;

public final class DireWolf extends TamableAnimal implements GeoEntity, PlayerRideableJumping {
	public static final byte ACTION_NONE = 0;
	public static final byte ACTION_BARK = 1;
	public static final byte ACTION_SHAKE = 2;

	private static final String BASE_CONTROLLER = "base_controller";
	private static final String BARK_CONTROLLER = "bark_controller";
	private static final String SHAKE_CONTROLLER = "shake_controller";
	private static final String BARK_TRIGGER = "bark";
	private static final String SHAKE_TRIGGER = "shake";
	private static final int BARK_WARNING_TICKS = 12;
	private static final float BARK_VOLUME = 0.8F;
	private static final int MOUNT_REQUEST_TIMEOUT_TICKS = 60;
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
	private static final EntityDataAccessor<Integer> DATA_BARK_END_TICK =
		SynchedEntityData.defineId(DireWolf.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> DATA_RIDDEN_RUNNING =
		SynchedEntityData.defineId(DireWolf.class, EntityDataSerializers.BOOLEAN);

	private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);
	private CautiousPlayerGoal cautiousPlayerGoal;
	private int actionTicks;
	private int idleTicks;
	private int layDecisionTick;
	private boolean layDecision;
	private boolean idleEpisode;
	private int wetExposureTicks;
	private int wetExposureRequired = 80;
	private boolean shakePending;
	private int shakeCooldownTicks;
	private int statsVersion = DireWolfBalance.CURRENT_STATS_VERSION;
	private boolean riderJumpPending;
	private int riderJumpCooldown;
	private @Nullable UUID pendingMountPlayer;
	private int pendingMountTicks;
	private @Nullable Player forcedThreat;

	private enum BarkReason {
		WARNING,
		AMBIENT
	}

	public DireWolf(EntityType<? extends DireWolf> type, Level level) {
		super(type, level);
		this.setTame(false, false);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Animal.createAnimalAttributes()
			.add(Attributes.MAX_HEALTH, DireWolfBalance.WILD_MAX_HEALTH)
			.add(Attributes.MOVEMENT_SPEED, DireWolfBalance.BASE_MOVEMENT_SPEED)
			.add(Attributes.ATTACK_DAMAGE, DireWolfBalance.ATTACK_DAMAGE)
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
		// Mob invokes this method from its constructor, before DireWolf field
		// initializers run. Construct subclass-owned goals here so a real goal,
		// rather than the field's initial null value, reaches GoalSelector.
		this.cautiousPlayerGoal = new CautiousPlayerGoal();
		this.goalSelector.addGoal(0, new FloatGoal(this));
		this.goalSelector.addGoal(1, new SitWhenOrderedToGoal(this));
		this.goalSelector.addGoal(2, this.cautiousPlayerGoal);
		this.goalSelector.addGoal(3, new MeleeAttackGoal(this, DireWolfBalance.RUN_NAVIGATION_SPEED, true));
		this.goalSelector.addGoal(4, new DireWolfFollowOwnerGoal());
		this.goalSelector.addGoal(5, new BreedGoal(this, 1.0));
		this.goalSelector.addGoal(
			7,
			new WaterAvoidingRandomStrollGoal(this, DireWolfBalance.CALM_STROLL_NAVIGATION_SPEED)
		);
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
		entityData.define(DATA_BARK_END_TICK, 0);
		entityData.define(DATA_RIDDEN_RUNNING, false);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putInt("ShakeCooldown", this.shakeCooldownTicks);
		output.putInt("IaDireWolfStatsVersion", this.statsVersion);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		int savedStatsVersion = input.getIntOr("IaDireWolfStatsVersion", 0);
		if (DireWolfBalance.needsMigration(savedStatsVersion)) {
			this.migrateStats();
			this.statsVersion = DireWolfBalance.CURRENT_STATS_VERSION;
		} else {
			this.statsVersion = savedStatsVersion;
		}
		this.shakeCooldownTicks = Math.max(0, input.getIntOr("ShakeCooldown", 0));
		this.setLaying(false);
		this.setFleeing(false);
		this.entityData.set(DATA_ACTION, ACTION_NONE);
		this.entityData.set(DATA_BARK_END_TICK, 0);
		this.entityData.set(DATA_RIDDEN_RUNNING, false);
		this.riderJumpPending = false;
		this.riderJumpCooldown = 0;
		this.clearPendingMount();
	}

	private void migrateStats() {
		double oldMaxHealth = this.getMaxHealth();
		float oldHealth = this.getHealth();
		double newMaxHealth = DireWolfBalance.maxHealth(this.isTame());
		this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(newMaxHealth);
		this.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(DireWolfBalance.ATTACK_DAMAGE);
		this.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(DireWolfBalance.BASE_MOVEMENT_SPEED);
		this.setHealth(DireWolfBalance.migrateHealth(oldHealth, oldMaxHealth, newMaxHealth));
	}

	@Override
	public void tick() {
		super.tick();
		if (this.level() instanceof ServerLevel serverLevel) {
			this.tickPendingMount(serverLevel);
		}
		if (!this.level().isClientSide() && this.isVehicle() && this.getControllingPassenger() == null) {
			for (Entity passenger : List.copyOf(this.getPassengers())) {
				passenger.stopRiding();
			}
		}
		if (this.riderJumpCooldown > 0) {
			this.riderJumpCooldown--;
		}
		if (!this.isVehicle()) {
			this.riderJumpPending = false;
			if (!this.level().isClientSide() && this.entityData.get(DATA_RIDDEN_RUNNING)) {
				this.entityData.set(DATA_RIDDEN_RUNNING, false);
			}
		}
		if (this.level() instanceof ServerLevel serverLevel && this.isAlive()) {
			this.tickAction();
			this.tickIdlePose();
			this.tickWetness(serverLevel);
		}
	}

	private void tickAction() {
		if (this.actionTicks > 0 && --this.actionTicks == 0) {
			if (this.getActionState() == ACTION_BARK) {
				this.entityData.set(DATA_BARK_END_TICK, 0);
			}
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
			&& !this.isVehicle()
			&& !this.isOrderedToSit()
			&& !this.isFleeing()
			&& this.getActionState() != ACTION_SHAKE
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

		if (!this.isVehicle() && DireWolfBehaviorPolicy.canStartShake(
			this.shakePending,
			this.onGround(),
			this.isOrderedToSit(),
			this.isFleeing(),
			this.getActionState(),
			this.shakeCooldownTicks
		)) {
			this.setLaying(false);
			this.startAction(ACTION_SHAKE, 23, SHAKE_CONTROLLER, SHAKE_TRIGGER);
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

	private void startAction(byte action, int durationTicks, String controllerName, String triggerName) {
		this.entityData.set(DATA_ACTION, action);
		this.actionTicks = durationTicks;
		this.triggerAnim(controllerName, triggerName);
	}

	private void stopCurrentAction() {
		byte action = this.getActionState();
		if (action == ACTION_BARK) {
			this.stopTriggeredAnim(BARK_CONTROLLER, BARK_TRIGGER);
			this.entityData.set(DATA_BARK_END_TICK, 0);
		} else if (action == ACTION_SHAKE) {
			this.stopTriggeredAnim(SHAKE_CONTROLLER, SHAKE_TRIGGER);
		}

		this.entityData.set(DATA_ACTION, ACTION_NONE);
		this.actionTicks = 0;
	}

	private void startWarningBark() {
		this.setLaying(false);
		this.navigation.stop();
		this.performBark(BarkReason.WARNING);
	}

	private boolean performBark(BarkReason reason) {
		if (!DireWolfBehaviorPolicy.canStartBark(
			this.level() instanceof ServerLevel,
			this.isAlive(),
			this.isRemoved(),
			this.getActionState(),
			this.isBarking()
		) || (reason == BarkReason.AMBIENT && (this.forcedThreat != null || this.isFleeing()))) {
			return false;
		}

		this.entityData.set(DATA_BARK_END_TICK, this.tickCount + BARK_WARNING_TICKS);
		this.startAction(ACTION_BARK, BARK_WARNING_TICKS, BARK_CONTROLLER, BARK_TRIGGER);
		this.playSound(
			this.wolfSounds().ambientSound().value(),
			BARK_VOLUME,
			DireWolfBehaviorPolicy.barkPitch(this.random.nextFloat())
		);
		return true;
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
			this.setInSittingPose(false);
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

			if (this.isOwnedBy(player)
				&& player.isSecondaryUseActive()
				&& stack.is(Items.SADDLE)
				&& !this.hasItemInSlot(EquipmentSlot.SADDLE)
				&& this.canUseSlot(EquipmentSlot.SADDLE)
				&& this.isEquippableInSlot(stack, EquipmentSlot.SADDLE)) {
				if (!this.level().isClientSide()) {
					this.clearPendingMount();
					this.setItemSlot(EquipmentSlot.SADDLE, stack.copyWithCount(1));
					this.setGuaranteedDrop(EquipmentSlot.SADDLE);
					if (!player.hasInfiniteMaterials()) {
						stack.shrink(1);
					}
				}
				return this.level().isClientSide() ? InteractionResult.SUCCESS : InteractionResult.SUCCESS_SERVER;
			}

			InteractionResult parentResult = super.mobInteract(player, hand);
			if (parentResult.consumesAction() || !this.isOwnedBy(player) || !stack.isEmpty()) {
				return parentResult;
			}

			if (player.isSecondaryUseActive() && this.canPlayerMount(player)) {
				if (!this.level().isClientSide()) {
					this.pendingMountPlayer = player.getUUID();
					this.pendingMountTicks = MOUNT_REQUEST_TIMEOUT_TICKS;
				}
				return this.level().isClientSide() ? InteractionResult.SUCCESS : InteractionResult.SUCCESS_SERVER;
			}
			if (!player.isSecondaryUseActive() && !this.isVehicle()) {
				if (!this.level().isClientSide()) {
					this.clearPendingMount();
					this.toggleOrderedSit();
				}
				return InteractionResult.SUCCESS.withoutItem();
			}
			return InteractionResult.PASS;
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
			this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(DireWolfBalance.TAMED_MAX_HEALTH);
			this.setHealth((float)DireWolfBalance.TAMED_MAX_HEALTH);
		} else {
			this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(DireWolfBalance.WILD_MAX_HEALTH);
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
			&& !this.isVehicle()
			&& !other.isVehicle()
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
		if (this.getTarget() != null) {
			return this.wolfSounds().growlSound().value();
		}
		if (this.random.nextInt(3) == 0) {
			return this.isTame() && this.getHealth() < 20.0F
				? this.wolfSounds().whineSound().value()
				: this.wolfSounds().pantSound().value();
		}
		return this.wolfSounds().ambientSound().value();
	}

	@Override
	public void playAmbientSound() {
		if (!(this.level() instanceof ServerLevel) || !this.isAlive() || this.isRemoved()) {
			return;
		}

		SoundEvent ambientSound = this.getAmbientSound();
		if (ambientSound.equals(this.wolfSounds().ambientSound().value())) {
			this.performBark(BarkReason.AMBIENT);
		} else {
			this.makeSound(ambientSound);
		}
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

	public boolean isBarking() {
		return this.entityData.get(DATA_BARK_END_TICK) > this.tickCount;
	}

	public boolean shouldRunAnimation() {
		if (this.isVehicle()) {
			return this.isMountedRunning();
		}
		LivingEntity owner = this.getOwner();
		return this.isFleeing()
			|| this.getTarget() != null
			|| this.isTame() && owner != null && this.distanceToSqr(owner) > 100.0;
	}

	public boolean isMountedRunning() {
		return this.entityData.get(DATA_RIDDEN_RUNNING);
	}

	@Override
	public boolean canUseSlot(EquipmentSlot slot) {
		if (slot == EquipmentSlot.SADDLE) {
			return this.isAlive() && this.isTame() && !this.isBaby();
		}
		return super.canUseSlot(slot);
	}

	@Override
	protected boolean canDispenserEquipIntoSlot(EquipmentSlot slot) {
		return slot == EquipmentSlot.SADDLE
			? this.canUseSlot(slot) && !this.isVehicle()
			: super.canDispenserEquipIntoSlot(slot);
	}

	@Override
	protected boolean canShearEquipment(Player player) {
		return this.isOwnedBy(player) && !this.isVehicle();
	}

	private boolean canPlayerMount(Player player) {
		return !player.isSpectator()
			&& !player.isPassenger()
			&& !this.isRemoved()
			&& DireWolfRidingPolicy.canMount(
			this.isTame(),
			!this.isBaby(),
			this.isOwnedBy(player),
			this.isSaddled(),
			this.isAlive(),
			player.isAlive(),
			this.isVehicle(),
			this.getActionState() == ACTION_SHAKE
		);
	}

	private void prepareForRiding() {
		this.setOrderedToSit(false);
		this.setInSittingPose(false);
		this.setLaying(false);
		this.navigation.stop();
		this.setTarget(null);
		this.jumping = false;
	}

	private void tickPendingMount(ServerLevel level) {
		if (this.pendingMountPlayer == null) {
			return;
		}
		Player player = level.getPlayerByUUID(this.pendingMountPlayer);
		if (--this.pendingMountTicks <= 0
			|| player == null
			|| player.level() != this.level()
			|| this.distanceToSqr(player) > 16.0
			|| !this.canPlayerMount(player)) {
			this.clearPendingMount();
			return;
		}
		if (!player.isShiftKeyDown()) {
			this.prepareForRiding();
			if (player.startRiding(this)) {
				this.clearPendingMount();
			}
		}
	}

	private void clearPendingMount() {
		this.pendingMountPlayer = null;
		this.pendingMountTicks = 0;
	}

	private void toggleOrderedSit() {
		boolean shouldSit = !this.isOrderedToSit();
		this.setLaying(false);
		if (this.isActing()) {
			this.stopCurrentAction();
		}
		this.setOrderedToSit(shouldSit);
		if (!shouldSit) {
			this.setInSittingPose(false);
		}
		this.jumping = false;
		this.navigation.stop();
		this.setTarget(null);
	}

	@Override
	protected boolean canAddPassenger(Entity passenger) {
		return passenger instanceof Player player && this.canPlayerMount(player);
	}

	@Override
	protected void addPassenger(Entity passenger) {
		super.addPassenger(passenger);
		this.prepareForRiding();
		passenger.absSnapRotationTo(this.getYRot(), passenger.getXRot());
		if (!this.level().isClientSide()) {
			this.updateControlFlags();
		}
	}

	@Override
	protected void removePassenger(Entity passenger) {
		super.removePassenger(passenger);
		this.riderJumpPending = false;
		this.entityData.set(DATA_RIDDEN_RUNNING, false);
		this.setLaying(false);
		this.setInSittingPose(false);
		this.navigation.stop();
		if (!this.level().isClientSide()) {
			this.updateControlFlags();
		}
	}

	@Override
	public @Nullable LivingEntity getControllingPassenger() {
		Entity firstPassenger = this.getFirstPassenger();
		if (firstPassenger instanceof Player player
			&& this.getPassengers().size() == 1
			&& this.isTame()
			&& !this.isBaby()
			&& this.isSaddled()
			&& this.isOwnedBy(player)
			&& player.isAlive()) {
			return player;
		}
		return null;
	}

	@Override
	protected void updateControlFlags() {
		super.updateControlFlags();
		boolean playerControlled = this.getControllingPassenger() instanceof Player;
		if (playerControlled) {
			this.goalSelector.setControlFlag(Goal.Flag.MOVE, false);
			this.goalSelector.setControlFlag(Goal.Flag.JUMP, false);
			this.goalSelector.setControlFlag(Goal.Flag.LOOK, false);
		}
		this.targetSelector.setControlFlag(Goal.Flag.TARGET, !playerControlled);
	}

	@Override
	protected Vec3 getRiddenInput(Player controller, Vec3 selfInput) {
		DireWolfRidingPolicy.RiddenInput input =
			DireWolfRidingPolicy.riddenInput(controller.xxa, controller.zza);
		return new Vec3(input.sideways(), 0.0, input.forward());
	}

	@Override
	protected float getRiddenSpeed(Player controller) {
		return (float)DireWolfRidingPolicy.riddenSpeed(
			this.getAttributeValue(Attributes.MOVEMENT_SPEED),
			DireWolfBalance.NOMINAL_RUN_MOVEMENT_SPEED,
			controller.isSprinting(),
			this.isInWater()
		);
	}

	@Override
	public boolean canSprint() {
		return this.isAlive()
			&& this.isSaddled()
			&& this.getControllingPassenger() instanceof Player;
	}

	@Override
	protected void tickRidden(Player controller, Vec3 riddenInput) {
		this.prepareForRiding();
		float yawDifference = Mth.wrapDegrees(controller.getYRot() - this.getYRot());
		float smoothedYaw = this.getYRot() + Mth.clamp(yawDifference, -25.0F, 25.0F);
		this.setYRot(smoothedYaw);
		this.setXRot(Mth.clamp(controller.getXRot() * 0.25F, -20.0F, 20.0F));
		this.yRotO = this.getYRot();
		this.yBodyRot = this.getYRot();
		this.yHeadRot = this.getYRot();

		boolean moving = riddenInput.horizontalDistanceSqr() > 1.0E-6;
		boolean running = moving && controller.isSprinting() && !this.isInWater();
		if (!this.level().isClientSide() && this.entityData.get(DATA_RIDDEN_RUNNING) != running) {
			this.entityData.set(DATA_RIDDEN_RUNNING, running);
		}

		if (this.riderJumpPending && this.onGround() && this.riderJumpCooldown == 0 && !this.isInWater()) {
			if (this.isLocalInstanceAuthoritative()) {
				this.jumpFromGround();
			}
			this.riderJumpPending = false;
			this.riderJumpCooldown = 10;
		}
	}

	@Override
	protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
		Vec3 seat = new Vec3(0.0, dimensions.height() * 0.79, -dimensions.width() * 0.08);
		return seat.yRot(-this.getYRot() * ((float)Math.PI / 180.0F));
	}

	@Override
	public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
		Direction forward = this.getMotionDirection();
		if (forward.getAxis() == Direction.Axis.Y) {
			forward = Direction.NORTH;
		}
		int[][] offsets = DismountHelper.offsetsForDirection(forward);
		BlockPos origin = this.blockPosition();
		int[] yOffsets = {0, 1, -1, 2};

		for (int radius = 1; radius <= 2; radius++) {
			for (int[] offset : offsets) {
				for (int yOffset : yOffsets) {
					BlockPos candidate = origin.offset(offset[0] * radius, yOffset, offset[1] * radius);
					if (!this.isSafeDismountArea(candidate)) {
						continue;
					}
					Vec3 location = DismountHelper.findSafeDismountLocation(
						passenger.getType(),
						this.level(),
						candidate,
						true
					);
					if (location != null) {
						return location;
					}
				}
			}
		}
		return super.getDismountLocationForPassenger(passenger);
	}

	private boolean isSafeDismountArea(BlockPos pos) {
		return this.level().getFluidState(pos).isEmpty()
			&& this.level().getFluidState(pos.above()).isEmpty()
			&& !this.level().getBlockState(pos).is(Blocks.POWDER_SNOW)
			&& !this.level().getBlockState(pos.below()).is(Blocks.POWDER_SNOW);
	}

	@Override
	public void onPlayerJump(int jumpAmount) {
		if (this.canJump()) {
			this.riderJumpPending = true;
		}
	}

	@Override
	public boolean canJump() {
		return this.getControllingPassenger() instanceof Player
			&& this.isAlive()
			&& this.onGround()
			&& !this.isInWater()
			&& !this.isInSittingPose()
			&& this.getActionState() != ACTION_SHAKE
			&& this.riderJumpCooldown == 0;
	}

	@Override
	public void handleStartJump(int jumpScale) {
		if (this.canJump()) {
			this.riderJumpPending = true;
			if (!this.level().isClientSide()) {
				this.playSound(SoundEvents.HORSE_JUMP, 0.4F, 1.0F);
			}
		}
	}

	@Override
	public void handleStopJump() {
	}

	@Override
	public int getJumpCooldown() {
		return this.riderJumpCooldown;
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(
			new AnimationController<DireWolf>(BASE_CONTROLLER, 4, test -> {
				DireWolf wolf = test.animatable();
				boolean moving = test.isMoving()
					|| wolf.getDeltaMovement().horizontalDistanceSqr() > 0.0004;
				return switch (DireWolfBehaviorPolicy.selectBaseAnimation(
					wolf.isVehicle(),
					moving,
					wolf.shouldRunAnimation(),
					wolf.isInSittingPose(),
					wolf.isLaying()
				)) {
					case RUNNING -> test.setAndContinue(RUN);
					case WALKING -> test.setAndContinue(WALK);
					case SITTING -> test.setAndContinue(SIT);
					case LAYING -> test.setAndContinue(LAY);
					case STANDING -> test.setAndContinue(IDLE);
				};
			}),
			new AnimationController<DireWolf>(BARK_CONTROLLER, 1, test -> PlayState.STOP)
				.triggerableAnim(BARK_TRIGGER, BARK),
			new AnimationController<DireWolf>(SHAKE_CONTROLLER, 3, test -> PlayState.STOP)
				.triggerableAnim(SHAKE_TRIGGER, SHAKE)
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

	private final class DireWolfFollowOwnerGoal extends Goal {
		private static final float START_DISTANCE = 10.0F;
		private static final float STOP_DISTANCE = 2.0F;
		private final PathNavigation followNavigation;
		private @Nullable LivingEntity owner;
		private int timeToRecalculatePath;
		private float oldWaterCost;

		private DireWolfFollowOwnerGoal() {
			this.followNavigation = DireWolf.this.getNavigation();
			this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
			if (!(this.followNavigation instanceof GroundPathNavigation)
				&& !(this.followNavigation instanceof FlyingPathNavigation)) {
				throw new IllegalArgumentException("Unsupported mob type for DireWolfFollowOwnerGoal");
			}
		}

		@Override
		public boolean canUse() {
			LivingEntity candidateOwner = DireWolf.this.getOwner();
			if (candidateOwner == null
				|| DireWolf.this.unableToMoveToOwner()
				|| DireWolf.this.distanceToSqr(candidateOwner) < START_DISTANCE * START_DISTANCE) {
				return false;
			}
			this.owner = candidateOwner;
			return true;
		}

		@Override
		public boolean canContinueToUse() {
			return !this.followNavigation.isDone()
				&& !DireWolf.this.unableToMoveToOwner()
				&& DireWolf.this.distanceToSqr(this.owner) > STOP_DISTANCE * STOP_DISTANCE;
		}

		@Override
		public void start() {
			this.timeToRecalculatePath = 0;
			this.oldWaterCost = DireWolf.this.getPathfindingMalus(PathType.WATER);
			DireWolf.this.setPathfindingMalus(PathType.WATER, 0.0F);
		}

		@Override
		public void stop() {
			this.owner = null;
			this.followNavigation.stop();
			DireWolf.this.setPathfindingMalus(PathType.WATER, this.oldWaterCost);
		}

		@Override
		public void tick() {
			boolean shouldTeleport = DireWolf.this.shouldTryTeleportToOwner();
			if (!shouldTeleport) {
				DireWolf.this.getLookControl().setLookAt(
					this.owner,
					10.0F,
					DireWolf.this.getMaxHeadXRot()
				);
			}

			if (--this.timeToRecalculatePath <= 0) {
				this.timeToRecalculatePath = this.adjustedTickDelay(10);
				if (shouldTeleport) {
					DireWolf.this.tryToTeleportToOwner();
				} else {
					double followSpeed = DireWolf.this.distanceToSqr(this.owner) > 100.0
						? DireWolfBalance.RUN_NAVIGATION_SPEED
						: DireWolfBalance.SHORT_FOLLOW_NAVIGATION_SPEED;
					this.followNavigation.moveTo(this.owner, followSpeed);
				}
			}
		}
	}

	private final class CautiousPlayerGoal extends Goal {
		private static final double AWARENESS_RANGE = 12.0;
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
			if (DireWolf.this.isActing()) {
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
				this.warningTicks = BARK_WARNING_TICKS;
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
					&& DireWolf.this.navigation.moveTo(
						destination.x,
						destination.y,
						destination.z,
						DireWolfBalance.RUN_NAVIGATION_SPEED
					)) {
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
