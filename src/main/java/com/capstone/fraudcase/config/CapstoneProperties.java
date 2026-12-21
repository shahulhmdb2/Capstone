package com.capstone.fraudcase.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Externalised capstone configuration (see application.yml). */
@ConfigurationProperties("capstone")
public class CapstoneProperties {

    private String processorMode = "llm";
    private boolean humanReviewRequired = true;
    private int maxModelAttempts = 2;
    private String promptVersion = "v1";
    private Retrieval retrieval = new Retrieval();
    private Tools tools = new Tools();
    private Safety safety = new Safety();
    private Memory memory = new Memory();

    public static class Retrieval {
        private int topK = 4;
        private double similarityThreshold = 0.35;
        private String knowledgeLocation = "classpath:knowledge";

        public int getTopK() { return topK; }
        public void setTopK(int v) { this.topK = v; }
        public double getSimilarityThreshold() { return similarityThreshold; }
        public void setSimilarityThreshold(double v) { this.similarityThreshold = v; }
        public String getKnowledgeLocation() { return knowledgeLocation; }
        public void setKnowledgeLocation(String v) { this.knowledgeLocation = v; }
    }

    public static class Tools {
        private String deterministicSeed = "training-v118";
        private long timeoutMs = 2000;

        public String getDeterministicSeed() { return deterministicSeed; }
        public void setDeterministicSeed(String v) { this.deterministicSeed = v; }
        public long getTimeoutMs() { return timeoutMs; }
        public void setTimeoutMs(long v) { this.timeoutMs = v; }
    }

    public static class Safety {
        private boolean allowFinancialActions = false;
        private boolean allowCustomerContact = false;

        public boolean isAllowFinancialActions() { return allowFinancialActions; }
        public void setAllowFinancialActions(boolean v) { this.allowFinancialActions = v; }
        public boolean isAllowCustomerContact() { return allowCustomerContact; }
        public void setAllowCustomerContact(boolean v) { this.allowCustomerContact = v; }
    }

    public static class Memory {
        private int maxMessages = 20;

        public int getMaxMessages() { return maxMessages; }
        public void setMaxMessages(int v) { this.maxMessages = v; }
    }

    public String getProcessorMode() { return processorMode; }
    public void setProcessorMode(String v) { this.processorMode = v; }
    public boolean isHumanReviewRequired() { return humanReviewRequired; }
    public void setHumanReviewRequired(boolean v) { this.humanReviewRequired = v; }
    public int getMaxModelAttempts() { return maxModelAttempts; }
    public void setMaxModelAttempts(int v) { this.maxModelAttempts = v; }
    public String getPromptVersion() { return promptVersion; }
    public void setPromptVersion(String v) { this.promptVersion = v; }
    public Retrieval getRetrieval() { return retrieval; }
    public void setRetrieval(Retrieval v) { this.retrieval = v; }
    public Tools getTools() { return tools; }
    public void setTools(Tools v) { this.tools = v; }
    public Safety getSafety() { return safety; }
    public void setSafety(Safety v) { this.safety = v; }
    public Memory getMemory() { return memory; }
    public void setMemory(Memory v) { this.memory = v; }
}
