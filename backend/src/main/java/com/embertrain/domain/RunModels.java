package com.embertrain.domain;

import com.embertrain.config.GameConfig;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class RunModels {

    public static class CardInstance {
        private String uid;
        private String id;
        private boolean upgraded;

        public CardInstance() {}
        public CardInstance(String uid, String id, boolean upgraded) {
            this.uid = uid;
            this.id = id;
            this.upgraded = upgraded;
        }
        public CardInstance copy() { return new CardInstance(uid, id, upgraded); }

        public String getUid() { return uid; }
        public void setUid(String uid) { this.uid = uid; }
        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        public boolean isUpgraded() { return upgraded; }
        public void setUpgraded(boolean upgraded) { this.upgraded = upgraded; }
    }

    public static class EnemyState {
        private String name;
        private String location;
        private String art;
        private int hp;
        private int maxHp;
        private int armor;
        private int maxArmor;
        private int intentIndex;
        private boolean exposed;
        private List<GameConfig.IntentDef> pattern = new ArrayList<>();

        public GameConfig.IntentDef currentIntent() {
            return pattern.get(intentIndex % pattern.size());
        }

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getLocation() { return location; }
        public void setLocation(String location) { this.location = location; }
        public String getArt() { return art; }
        public void setArt(String art) { this.art = art; }
        public int getHp() { return hp; }
        public void setHp(int hp) { this.hp = hp; }
        public int getMaxHp() { return maxHp; }
        public void setMaxHp(int maxHp) { this.maxHp = maxHp; }
        public int getArmor() { return armor; }
        public void setArmor(int armor) { this.armor = armor; }
        public int getMaxArmor() { return maxArmor; }
        public void setMaxArmor(int maxArmor) { this.maxArmor = maxArmor; }
        public int getIntentIndex() { return intentIndex; }
        public void setIntentIndex(int intentIndex) { this.intentIndex = intentIndex; }
        public boolean isExposed() { return exposed; }
        public void setExposed(boolean exposed) { this.exposed = exposed; }
        public List<GameConfig.IntentDef> getPattern() { return pattern; }
        public void setPattern(List<GameConfig.IntentDef> pattern) { this.pattern = pattern; }
    }

    public static class BattleState {
        private int turn;
        private int energy;
        private int maxEnergy;
        private int block;
        private int heat;
        private boolean condenserUsedThisBattle;
        private boolean pressurizedLv2UsedThisBattle;
        private boolean lastCardRaisedHeat;
        private List<CardInstance> drawPile = new ArrayList<>();
        private List<CardInstance> hand = new ArrayList<>();
        private List<CardInstance> discardPile = new ArrayList<>();
        private List<CardInstance> exhaustPile = new ArrayList<>();
        private EnemyState enemy;

        public int getTurn() { return turn; }
        public void setTurn(int turn) { this.turn = turn; }
        public int getEnergy() { return energy; }
        public void setEnergy(int energy) { this.energy = energy; }
        public int getMaxEnergy() { return maxEnergy; }
        public void setMaxEnergy(int maxEnergy) { this.maxEnergy = maxEnergy; }
        public int getBlock() { return block; }
        public void setBlock(int block) { this.block = block; }
        public int getHeat() { return heat; }
        public void setHeat(int heat) { this.heat = heat; }
        public boolean isCondenserUsedThisBattle() { return condenserUsedThisBattle; }
        public void setCondenserUsedThisBattle(boolean condenserUsedThisBattle) { this.condenserUsedThisBattle = condenserUsedThisBattle; }
        public boolean isPressurizedLv2UsedThisBattle() { return pressurizedLv2UsedThisBattle; }
        public void setPressurizedLv2UsedThisBattle(boolean pressurizedLv2UsedThisBattle) { this.pressurizedLv2UsedThisBattle = pressurizedLv2UsedThisBattle; }
        public boolean isLastCardRaisedHeat() { return lastCardRaisedHeat; }
        public void setLastCardRaisedHeat(boolean lastCardRaisedHeat) { this.lastCardRaisedHeat = lastCardRaisedHeat; }
        public List<CardInstance> getDrawPile() { return drawPile; }
        public void setDrawPile(List<CardInstance> drawPile) { this.drawPile = drawPile; }
        public List<CardInstance> getHand() { return hand; }
        public void setHand(List<CardInstance> hand) { this.hand = hand; }
        public List<CardInstance> getDiscardPile() { return discardPile; }
        public void setDiscardPile(List<CardInstance> discardPile) { this.discardPile = discardPile; }
        public List<CardInstance> getExhaustPile() { return exhaustPile; }
        public void setExhaustPile(List<CardInstance> exhaustPile) { this.exhaustPile = exhaustPile; }
        public EnemyState getEnemy() { return enemy; }
        public void setEnemy(EnemyState enemy) { this.enemy = enemy; }
    }

    public static class RunState {
        private long seed;
        private int rngStep;
        private int nextCardUid = 1;
        private String moduleId;
        private int moduleLevel;
        private String phase; // battle | reward | repair | victory | defeat
        private int stageIndex;
        private int stagesWon;
        private int hp;
        private int maxHp;
        private boolean hasCapacitor;
        private boolean capacitorUsed;
        private int totalTurns;
        private int cardsPlayed;
        private int overheatTurns;
        private int suppliesEarned;
        private boolean settled;
        private List<CardInstance> deck = new ArrayList<>();
        private List<CardInstance> rewardOptions = new ArrayList<>();
        private List<String> pickedCards = new ArrayList<>();
        private BattleState battle;

        public String allocateUid() {
            return "c_" + (nextCardUid++);
        }

        public long getSeed() { return seed; }
        public void setSeed(long seed) { this.seed = seed; }
        public int getRngStep() { return rngStep; }
        public void setRngStep(int rngStep) { this.rngStep = rngStep; }
        public int getNextCardUid() { return nextCardUid; }
        public void setNextCardUid(int nextCardUid) { this.nextCardUid = nextCardUid; }
        public String getModuleId() { return moduleId; }
        public void setModuleId(String moduleId) { this.moduleId = moduleId; }
        public int getModuleLevel() { return moduleLevel; }
        public void setModuleLevel(int moduleLevel) { this.moduleLevel = moduleLevel; }
        public String getPhase() { return phase; }
        public void setPhase(String phase) { this.phase = phase; }
        public int getStageIndex() { return stageIndex; }
        public void setStageIndex(int stageIndex) { this.stageIndex = stageIndex; }
        public int getStagesWon() { return stagesWon; }
        public void setStagesWon(int stagesWon) { this.stagesWon = stagesWon; }
        public int getHp() { return hp; }
        public void setHp(int hp) { this.hp = hp; }
        public int getMaxHp() { return maxHp; }
        public void setMaxHp(int maxHp) { this.maxHp = maxHp; }
        public boolean isHasCapacitor() { return hasCapacitor; }
        public void setHasCapacitor(boolean hasCapacitor) { this.hasCapacitor = hasCapacitor; }
        public boolean isCapacitorUsed() { return capacitorUsed; }
        public void setCapacitorUsed(boolean capacitorUsed) { this.capacitorUsed = capacitorUsed; }
        public int getTotalTurns() { return totalTurns; }
        public void setTotalTurns(int totalTurns) { this.totalTurns = totalTurns; }
        public int getCardsPlayed() { return cardsPlayed; }
        public void setCardsPlayed(int cardsPlayed) { this.cardsPlayed = cardsPlayed; }
        public int getOverheatTurns() { return overheatTurns; }
        public void setOverheatTurns(int overheatTurns) { this.overheatTurns = overheatTurns; }
        public int getSuppliesEarned() { return suppliesEarned; }
        public void setSuppliesEarned(int suppliesEarned) { this.suppliesEarned = suppliesEarned; }
        public boolean isSettled() { return settled; }
        public void setSettled(boolean settled) { this.settled = settled; }
        public List<CardInstance> getDeck() { return deck; }
        public void setDeck(List<CardInstance> deck) { this.deck = deck; }
        public List<CardInstance> getRewardOptions() { return rewardOptions; }
        public void setRewardOptions(List<CardInstance> rewardOptions) { this.rewardOptions = rewardOptions; }
        public List<String> getPickedCards() { return pickedCards; }
        public void setPickedCards(List<String> pickedCards) { this.pickedCards = pickedCards; }
        public BattleState getBattle() { return battle; }
        public void setBattle(BattleState battle) { this.battle = battle; }
    }

    public record DamageResult(int total, boolean boosted, boolean combo, boolean exposed) {}

    public static class GameEvent {
        private String type;
        private Map<String, Object> data = new HashMap<>();

        public GameEvent() {}
        public GameEvent(String type) { this.type = type; }

        public GameEvent with(String key, Object value) {
            this.data.put(key, value);
            return this;
        }

        public String getType() { return type; }
        public void setType(String type) { this.type = type; }
        public Map<String, Object> getData() { return data; }
        public void setData(Map<String, Object> data) { this.data = data; }
    }
}
