package fit.hutech.giuaky_buithanhthien_3028.services;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicReference;

@Service
public class GhnLocationService {
    private static final int GHN_CONNECT_TIMEOUT_MS = 1500;
    private static final int GHN_READ_TIMEOUT_MS = 2500;

    @Value("${ghn.token:}")
    private String ghnToken;

    @Value("${ghn.shop.id:0}")
    private Integer ghnShopId;

    @Value("${ghn.api-base-url:https://dev-online-gateway.ghn.vn}")
    private String ghnApiBaseUrl;

    @Value("${ghn.shipping.service-id:0}")
    private Integer ghnServiceId;

    @Value("${ghn.shipping.service-type-id:2}")
    private Integer ghnServiceTypeId;

    @Value("${ghn.shipping.from-ward-code:}")
    private String ghnFromWardCode;

    @Value("${ghn.shipping.default-weight:500}")
    private Integer ghnDefaultWeight;

    @Value("${ghn.shipping.default-length:20}")
    private Integer ghnDefaultLength;

    @Value("${ghn.shipping.default-width:15}")
    private Integer ghnDefaultWidth;

    @Value("${ghn.shipping.default-height:10}")
    private Integer ghnDefaultHeight;

    private final AtomicReference<List<Province>> provinceCache = new AtomicReference<>();
    private final ConcurrentMap<Integer, List<District>> districtCache = new ConcurrentHashMap<>();
    private final ConcurrentMap<Integer, List<Ward>> wardCache = new ConcurrentHashMap<>();

    private final RestClient restClient;

    public GhnLocationService() {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(GHN_CONNECT_TIMEOUT_MS);
        requestFactory.setReadTimeout(GHN_READ_TIMEOUT_MS);
        this.restClient = RestClient.builder()
                .requestFactory(requestFactory)
                .build();
    }

    public List<Province> getProvinces() {
        List<Province> cached = provinceCache.get();
        if (cached != null) {
            return cached;
        }

        List<Province> provinces = parseMasterDataList(
                callGhnApi("/shiip/public-api/master-data/province", HttpMethod.GET, null, false),
                node -> new Province(readInt(node, "ProvinceID"), readText(node, "ProvinceName"))
        );
        provinces.sort(Comparator.comparing(Province::getProvinceName, String.CASE_INSENSITIVE_ORDER));
        provinceCache.set(provinces);
        return provinces;
    }

    public List<District> getDistricts(Integer provinceId) {
        if (provinceId == null || provinceId <= 0) {
            throw new IllegalArgumentException("Province ID không hợp lệ.");
        }

        return districtCache.computeIfAbsent(provinceId, key -> {
            List<District> districts = parseMasterDataList(
                    callGhnApi("/shiip/public-api/master-data/district?province_id=" + key, HttpMethod.GET, null, false),
                    node -> new District(
                            readInt(node, "DistrictID"),
                            readInt(node, "ProvinceID"),
                            readText(node, "DistrictName")
                    )
            );
            districts.sort(Comparator.comparing(District::getDistrictName, String.CASE_INSENSITIVE_ORDER));
            return districts;
        });
    }

    public List<Ward> getWards(Integer districtId) {
        if (districtId == null || districtId <= 0) {
            throw new IllegalArgumentException("District ID không hợp lệ.");
        }

        return wardCache.computeIfAbsent(districtId, key -> {
            List<Ward> wards = parseMasterDataList(
                    callGhnApi("/shiip/public-api/master-data/ward", HttpMethod.POST, Map.of("district_id", key), false),
                    node -> new Ward(
                            readText(node, "WardCode"),
                            readInt(node, "DistrictID"),
                            readText(node, "WardName")
                    )
            );
            wards.sort(Comparator.comparing(Ward::getWardName, String.CASE_INSENSITIVE_ORDER));
            return wards;
        });
    }

    public BigDecimal calculateShippingFee(Integer fromDistrictId,
                                           String toWardCode,
                                           Integer toDistrictId,
                                           BigDecimal insuranceValue,
                                           Integer packageWeight) {
        validateFeeConfig();
        if (toDistrictId == null || toDistrictId <= 0 || toWardCode == null || toWardCode.isBlank()) {
            throw new IllegalArgumentException("Thiếu thông tin quận/huyện hoặc phường/xã nhận hàng.");
        }

        Map<String, Object> payload = new HashMap<>();
        payload.put("from_district_id", fromDistrictId);
        payload.put("from_ward_code", ghnFromWardCode.trim());
        payload.put("to_district_id", toDistrictId);
        payload.put("to_ward_code", toWardCode.trim());

        if (ghnServiceId != null && ghnServiceId > 0) {
            payload.put("service_id", ghnServiceId);
        }
        payload.put("service_type_id", ghnServiceTypeId == null || ghnServiceTypeId <= 0 ? 2 : ghnServiceTypeId);
        payload.put("weight", safePositiveInt(packageWeight, safePositiveInt(ghnDefaultWeight, 500)));
        payload.put("length", safePositiveInt(ghnDefaultLength, 20));
        payload.put("width", safePositiveInt(ghnDefaultWidth, 15));
        payload.put("height", safePositiveInt(ghnDefaultHeight, 10));
        payload.put("insurance_value", safeInsurance(insuranceValue));

        JsonObject root = callGhnApi("/shiip/public-api/v2/shipping-order/fee", HttpMethod.POST, payload, false);
        JsonObject data = root.getAsJsonObject("data");
        if (data == null || !data.has("total")) {
            throw new IllegalArgumentException("GHN không trả về phí vận chuyển hợp lệ.");
        }
        return BigDecimal.valueOf(data.get("total").getAsLong());
    }

    private int safeInsurance(BigDecimal insuranceValue) {
        if (insuranceValue == null || insuranceValue.signum() < 0) {
            return 0;
        }
        BigDecimal capped = insuranceValue.min(BigDecimal.valueOf(5_000_000));
        return capped.intValue();
    }

    private int safePositiveInt(Integer value, int fallback) {
        return value == null || value <= 0 ? fallback : value;
    }

    private <T> List<T> parseMasterDataList(JsonObject root, ItemMapper<T> mapper) {
        JsonElement dataElement = root.get("data");
        if (dataElement == null || !dataElement.isJsonArray()) {
            return List.of();
        }

        JsonArray data = dataElement.getAsJsonArray();
        List<T> result = new ArrayList<>();
        for (JsonElement item : data) {
            if (item != null && item.isJsonObject()) {
                result.add(mapper.map(item.getAsJsonObject()));
            }
        }
        return result;
    }

    private JsonObject callGhnApi(String path,
                                  HttpMethod method,
                                  Object body,
                                  boolean includeShopId) {
        validateCommonConfig();
        String url = ghnApiBaseUrl + path;

        String rawResponse;
        try {
            RestClient.RequestBodySpec request = restClient.method(method)
                    .uri(url)
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("Token", ghnToken.trim());

            if (includeShopId && ghnShopId != null && ghnShopId > 0) {
                request.header("ShopId", String.valueOf(ghnShopId));
            }

            if (body == null) {
                rawResponse = request.retrieve().body(String.class);
            } else {
                rawResponse = request.body(body).retrieve().body(String.class);
            }
        } catch (RestClientResponseException e) {
            String detail = "GHN HTTP " + e.getStatusCode().value() + " - " + truncate(e.getResponseBodyAsString(), 500);
            throw new IllegalArgumentException("Không thể gọi GHN (" + path + "). " + detail, e);
        } catch (RestClientException e) {
            throw new IllegalArgumentException(
                    "Không thể kết nối GHN (" + path + "). "
                            + e.getClass().getSimpleName() + ": " + rootCauseMessage(e),
                    e
            );
        }

        try {
            JsonObject root = JsonParser.parseString(rawResponse == null ? "{}" : rawResponse).getAsJsonObject();
            int code = root.has("code") ? root.get("code").getAsInt() : 500;
            if (code != 200) {
                String message = root.has("message") ? root.get("message").getAsString() : "Không xác định";
                String codeMessage = root.has("code_message") ? root.get("code_message").getAsString() : "";
                throw new IllegalArgumentException("GHN trả về lỗi (code=" + code + "): " + message
                        + (codeMessage.isBlank() ? "" : " [" + codeMessage + "]"));
            }
            return root;
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Không đọc được phản hồi từ GHN.", e);
        }
    }

    private void validateCommonConfig() {
        if (ghnToken == null || ghnToken.isBlank()) {
            throw new IllegalArgumentException("Thiếu GHN token. Vui lòng cấu hình GHN_TOKEN trong .env.");
        }
    }

    private void validateFeeConfig() {
        validateCommonConfig();
        if (ghnFromWardCode == null || ghnFromWardCode.isBlank()) {
            throw new IllegalArgumentException("Thiếu mã phường lấy hàng. Vui lòng cấu hình GHN_FROM_WARD_CODE trong .env.");
        }
    }

    private int readInt(JsonObject node, String key) {
        if (node == null || !node.has(key) || node.get(key).isJsonNull()) {
            return 0;
        }
        return node.get(key).getAsInt();
    }

    private String readText(JsonObject node, String key) {
        if (node == null || !node.has(key) || node.get(key).isJsonNull()) {
            return "";
        }
        return node.get(key).getAsString();
    }

    private String rootCauseMessage(Throwable throwable) {
        Throwable current = throwable;
        while (current.getCause() != null) {
            current = current.getCause();
        }
        return current.getMessage() == null ? "unknown" : current.getMessage();
    }

    private String truncate(String text, int maxLength) {
        if (text == null || text.isBlank()) {
            return "(empty body)";
        }
        return text.length() <= maxLength ? text : text.substring(0, maxLength) + "...";
    }

    @FunctionalInterface
    private interface ItemMapper<T> {
        T map(JsonObject node);
    }

    public static class Province {
        private final Integer provinceId;
        private final String provinceName;

        public Province(Integer provinceId, String provinceName) {
            this.provinceId = provinceId;
            this.provinceName = provinceName;
        }

        public Integer getProvinceId() {
            return provinceId;
        }

        public String getProvinceName() {
            return provinceName;
        }
    }

    public static class District {
        private final Integer districtId;
        private final Integer provinceId;
        private final String districtName;

        public District(Integer districtId, Integer provinceId, String districtName) {
            this.districtId = districtId;
            this.provinceId = provinceId;
            this.districtName = districtName;
        }

        public Integer getDistrictId() {
            return districtId;
        }

        public Integer getProvinceId() {
            return provinceId;
        }

        public String getDistrictName() {
            return districtName;
        }
    }

    public static class Ward {
        private final String wardCode;
        private final Integer districtId;
        private final String wardName;

        public Ward(String wardCode, Integer districtId, String wardName) {
            this.wardCode = wardCode;
            this.districtId = districtId;
            this.wardName = wardName;
        }

        public String getWardCode() {
            return wardCode;
        }

        public Integer getDistrictId() {
            return districtId;
        }

        public String getWardName() {
            return wardName;
        }
    }
}
