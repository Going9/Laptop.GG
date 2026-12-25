package going9.laptopgg.web;

import going9.laptopgg.advice.NeedsForm;
import going9.laptopgg.catalog.InputText;

public class CheckForm extends NeedsForm {
    private static final int TEXT_MAX_LENGTH = 255;
    private static final int VALUE_MAX_LENGTH = 64;
    private String q;
    private String id;
    private String name;
    private String price;
    private String cpu;
    private String gpu;
    private String ram;
    private String storage;
    private String screen;
    private String weight;
    private String ramUpgradeable;
    private String targetOs;

    public String getQ() {
        return q;
    }

    public void setQ(String q) {
        this.q = InputText.sanitize(q, InputText.SEARCH_MAX_LENGTH);
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = InputText.sanitize(id, VALUE_MAX_LENGTH);
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = InputText.sanitize(name, TEXT_MAX_LENGTH);
    }

    public String getPrice() {
        return price;
    }

    public void setPrice(String price) {
        this.price = InputText.sanitize(price, VALUE_MAX_LENGTH);
    }

    public String getCpu() {
        return cpu;
    }

    public void setCpu(String cpu) {
        this.cpu = InputText.sanitize(cpu, TEXT_MAX_LENGTH);
    }

    public String getGpu() {
        return gpu;
    }

    public void setGpu(String gpu) {
        this.gpu = InputText.sanitize(gpu, TEXT_MAX_LENGTH);
    }

    public String getRam() {
        return ram;
    }

    public void setRam(String ram) {
        this.ram = InputText.sanitize(ram, VALUE_MAX_LENGTH);
    }

    public String getStorage() {
        return storage;
    }

    public void setStorage(String storage) {
        this.storage = InputText.sanitize(storage, VALUE_MAX_LENGTH);
    }

    public String getScreen() {
        return screen;
    }

    public void setScreen(String screen) {
        this.screen = InputText.sanitize(screen, VALUE_MAX_LENGTH);
    }

    public String getWeight() {
        return weight;
    }

    public void setWeight(String weight) {
        this.weight = InputText.sanitize(weight, VALUE_MAX_LENGTH);
    }

    public String getRamUpgradeable() {
        return ramUpgradeable;
    }

    public void setRamUpgradeable(String ramUpgradeable) {
        this.ramUpgradeable = InputText.sanitize(ramUpgradeable, VALUE_MAX_LENGTH);
    }

    public String getTargetOs() {
        return targetOs;
    }

    public void setTargetOs(String targetOs) {
        this.targetOs = InputText.sanitize(targetOs, TEXT_MAX_LENGTH);
    }
}
