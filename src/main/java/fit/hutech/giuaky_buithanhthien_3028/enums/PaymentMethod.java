package fit.hutech.giuaky_buithanhthien_3028.enums;

public enum PaymentMethod {
    CASH("Tiền mặt"),
    MOMO("Ví MoMo");
    
    private final String displayName;
    
    PaymentMethod(String displayName) {
        this.displayName = displayName;
    }
    
    public String getDisplayName() {
        return displayName;
    }
}
