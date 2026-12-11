package com.embertrain.config;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

public class GameConfig {
    private String configVersion;
    private List<String> starterDeckIds;
    private List<String> rewardPoolIds;
    private List<ModuleDef> modules;
    private List<CardDef> cards;
    private List<StageDef> stages;

    private transient Map<String, CardDef> cardMap;
    private transient Map<String, ModuleDef> moduleMap;

    public void initIndexes() {
        this.cardMap = cards.stream().collect(Collectors.toMap(CardDef::getId, Function.identity()));
        this.moduleMap = modules.stream().collect(Collectors.toMap(ModuleDef::getId, Function.identity()));
    }

    public CardDef getCard(String id) { return cardMap.get(id); }
    public ModuleDef getModule(String id) { return moduleMap.get(id); }

    public String getConfigVersion() { return configVersion; }
    public void setConfigVersion(String configVersion) { this.configVersion = configVersion; }
    public List<String> getStarterDeckIds() { return starterDeckIds; }
    public void setStarterDeckIds(List<String> starterDeckIds) { this.starterDeckIds = starterDeckIds; }
    public List<String> getRewardPoolIds() { return rewardPoolIds; }
    public void setRewardPoolIds(List<String> rewardPoolIds) { this.rewardPoolIds = rewardPoolIds; }
    public List<ModuleDef> getModules() { return modules; }
    public void setModules(List<ModuleDef> modules) { this.modules = modules; }
    public List<CardDef> getCards() { return cards; }
    public void setCards(List<CardDef> cards) { this.cards = cards; }
    public List<StageDef> getStages() { return stages; }
    public void setStages(List<StageDef> stages) { this.stages = stages; }

    public static class ModuleDef {
        private String id;
        private String name;
        private String tag;
        private int unlockCost;
        private int upgradeCost;
        private String lv1Desc;
        private String lv2Desc;

        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getTag() { return tag; }
        public void setTag(String tag) { this.tag = tag; }
        public int getUnlockCost() { return unlockCost; }
        public void setUnlockCost(int unlockCost) { this.unlockCost = unlockCost; }
        public int getUpgradeCost() { return upgradeCost; }
        public void setUpgradeCost(int upgradeCost) { this.upgradeCost = upgradeCost; }
        public String getLv1Desc() { return lv1Desc; }
        public void setLv1Desc(String lv1Desc) { this.lv1Desc = lv1Desc; }
        public String getLv2Desc() { return lv2Desc; }
        public void setLv2Desc(String lv2Desc) { this.lv2Desc = lv2Desc; }
    }

    public static class CardDef {
        private String id;
        private String name;
        private String category;
        private String categoryLabel;
        private boolean highTier;
        private int cost;
        private int damage;
        private boolean boostable;
        private int block;
        private int heatDelta;
        private String combo;
        private int comboBonus;
        private int energyGain;
        private boolean exhaust;
        private int drawIfOverheat;
        private int shredArmor;
        private String art;
        private String tempTint;
        private String desc;

        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getCategory() { return category; }
        public void setCategory(String category) { this.category = category; }
        public String getCategoryLabel() { return categoryLabel; }
        public void setCategoryLabel(String categoryLabel) { this.categoryLabel = categoryLabel; }
        public boolean isHighTier() { return highTier; }
        public void setHighTier(boolean highTier) { this.highTier = highTier; }
        public int getCost() { return cost; }
        public void setCost(int cost) { this.cost = cost; }
        public int getDamage() { return damage; }
        public void setDamage(int damage) { this.damage = damage; }
        public boolean isBoostable() { return boostable; }
        public void setBoostable(boolean boostable) { this.boostable = boostable; }
        public int getBlock() { return block; }
        public void setBlock(int block) { this.block = block; }
        public int getHeatDelta() { return heatDelta; }
        public void setHeatDelta(int heatDelta) { this.heatDelta = heatDelta; }
        public String getCombo() { return combo; }
        public void setCombo(String combo) { this.combo = combo; }
        public int getComboBonus() { return comboBonus; }
        public void setComboBonus(int comboBonus) { this.comboBonus = comboBonus; }
        public int getEnergyGain() { return energyGain; }
        public void setEnergyGain(int energyGain) { this.energyGain = energyGain; }
        public boolean isExhaust() { return exhaust; }
        public void setExhaust(boolean exhaust) { this.exhaust = exhaust; }
        public int getDrawIfOverheat() { return drawIfOverheat; }
        public void setDrawIfOverheat(int drawIfOverheat) { this.drawIfOverheat = drawIfOverheat; }
        public int getShredArmor() { return shredArmor; }
        public void setShredArmor(int shredArmor) { this.shredArmor = shredArmor; }
        public String getArt() { return art; }
        public void setArt(String art) { this.art = art; }
        public String getTempTint() { return tempTint; }
        public void setTempTint(String tempTint) { this.tempTint = tempTint; }
        public String getDesc() { return desc; }
        public void setDesc(String desc) { this.desc = desc; }
    }

    public static class IntentDef {
        private String type;
        private int value;
        private String label;

        public String getType() { return type; }
        public void setType(String type) { this.type = type; }
        public int getValue() { return value; }
        public void setValue(int value) { this.value = value; }
        public String getLabel() { return label; }
        public void setLabel(String label) { this.label = label; }
    }

    public static class StageDef {
        private int index;
        private String location;
        private String enemyName;
        private int maxHp;
        private int maxArmor;
        private String art;
        private List<IntentDef> pattern;

        public int getIndex() { return index; }
        public void setIndex(int index) { this.index = index; }
        public String getLocation() { return location; }
        public void setLocation(String location) { this.location = location; }
        public String getEnemyName() { return enemyName; }
        public void setEnemyName(String enemyName) { this.enemyName = enemyName; }
        public int getMaxHp() { return maxHp; }
        public void setMaxHp(int maxHp) { this.maxHp = maxHp; }
        public int getMaxArmor() { return maxArmor; }
        public void setMaxArmor(int maxArmor) { this.maxArmor = maxArmor; }
        public String getArt() { return art; }
        public void setArt(String art) { this.art = art; }
        public List<IntentDef> getPattern() { return pattern; }
        public void setPattern(List<IntentDef> pattern) { this.pattern = pattern; }
    }
}
