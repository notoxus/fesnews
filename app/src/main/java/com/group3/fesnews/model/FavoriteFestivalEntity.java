package com.group3.fesnews.model;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Index;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Local, account-scoped snapshot of a festival saved by the user. */
@Entity(
        tableName = "favorite_festivals",
        primaryKeys = {"accountId", "festivalId"},
        indices = {@Index(value = {"accountId", "savedAt"})}
)
public class FavoriteFestivalEntity {
    @NonNull public String accountId;
    @NonNull public String festivalId;
    @NonNull public String title;
    @NonNull public String category;
    @NonNull public String province;
    @NonNull public String address;
    public long startDate;
    public long endDate;
    public String bannerUrl;
    public String summary;
    @NonNull public String activitiesJson;
    public long lastUpdated;
    public boolean isNotified;
    public long savedAt;

    // Preserve map data so favorited details can be reconstructed offline.
    public double latitude;
    public double longitude;
    public String ggPlace;
    public String houseNum;
    public String street;
    public String ward;
    public String district;

    public FavoriteFestivalEntity(@NonNull String accountId, @NonNull String festivalId,
                                  @NonNull String title, @NonNull String category,
                                  @NonNull String province, @NonNull String address,
                                  long startDate, long endDate, String bannerUrl,
                                  String summary, @NonNull String activitiesJson,
                                  long lastUpdated, boolean isNotified, long savedAt,
                                  double latitude, double longitude, String ggPlace,
                                  String houseNum, String street, String ward, String district) {
        this.accountId = accountId;
        this.festivalId = festivalId;
        this.title = title;
        this.category = category;
        this.province = province;
        this.address = address;
        this.startDate = startDate;
        this.endDate = endDate;
        this.bannerUrl = bannerUrl;
        this.summary = summary;
        this.activitiesJson = activitiesJson;
        this.lastUpdated = lastUpdated;
        this.isNotified = isNotified;
        this.savedAt = savedAt;
        this.latitude = latitude;
        this.longitude = longitude;
        this.ggPlace = ggPlace;
        this.houseNum = houseNum;
        this.street = street;
        this.ward = ward;
        this.district = district;
    }

    public static FavoriteFestivalEntity fromFestival(String accountId, Festival festival,
                                                       long savedAt, boolean isNotified) {
        Location location = festival.getLocation();
        Address address = location != null ? location.getAddress() : null;
        String province = address != null && address.getProvince() != null ? address.getProvince() : "";
        String fullAddress = address == null ? "" : joinAddress(address);
        return new FavoriteFestivalEntity(
                accountId,
                festival.getId(),
                value(festival.getName()),
                festival.getCat() == null ? "" : festival.getCat().name(),
                province,
                fullAddress,
                festival.getStartDate(),
                festival.getEndDate(),
                festival.getImageUrl(),
                festival.getDescription(),
                encodeActivities(festival.getActivities()),
                festival.getUpdatedAt(),
                isNotified,
                savedAt,
                location == null ? 0 : location.getLatitude(),
                location == null ? 0 : location.getLongitude(),
                location == null ? null : location.getGgPlace(),
                address == null ? null : address.getHouseNum(),
                address == null ? null : address.getStreet(),
                address == null ? null : address.getWard(),
                address == null ? null : address.getDistrict());
    }

    public Festival toFestival() {
        CategoryEnum cat = null;
        try {
            if (!category.isEmpty()) cat = CategoryEnum.valueOf(category);
        } catch (IllegalArgumentException ignored) { }

        Address savedAddress = new Address(houseNum, street, ward, district, province);
        Location location = new Location(latitude, longitude, ggPlace, savedAddress);
        return new Festival(festivalId, title.isEmpty() ? "Lễ hội" : title, cat, startDate, endDate, summary,
                bannerUrl, decodeActivities(activitiesJson), lastUpdated, location);
    }

    private static String encodeActivities(List<FesActivity> activities) {
        JSONArray array = new JSONArray();
        if (activities != null) {
            for (FesActivity activity : activities) {
                if (activity == null) continue;
                JSONObject item = new JSONObject();
                try {
                    item.put("id", activity.getId());
                    item.put("name", activity.getName());
                    item.put("description", activity.getDescription());
                    item.put("venue", activity.getVenue());
                    item.put("startTime", activity.getStartTime());
                    item.put("endTime", activity.getEndTime());
                    array.put(item);
                } catch (JSONException ignored) { }
            }
        }
        return array.toString();
    }

    private static List<FesActivity> decodeActivities(String json) {
        List<FesActivity> activities = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(json == null || json.isEmpty() ? "[]" : json);
            for (int i = 0; i < array.length(); i++) {
                JSONObject item = array.getJSONObject(i);
                activities.add(new FesActivity(
                        item.optString("id", null), item.optString("name", null),
                        item.optString("description", null), item.optString("venue", null),
                        item.optLong("startTime"), item.optLong("endTime")));
            }
        } catch (JSONException ignored) { }
        return activities;
    }

    private static String joinAddress(Address address) {
        StringBuilder result = new StringBuilder();
        append(result, address.getHouseNum());
        append(result, address.getStreet());
        append(result, address.getWard());
        append(result, address.getDistrict());
        append(result, address.getProvince());
        return result.toString();
    }

    private static void append(StringBuilder result, String part) {
        if (part == null || part.trim().isEmpty()) return;
        if (result.length() > 0) result.append(", ");
        result.append(part.trim());
    }

    private static String value(String value) { return value == null ? "" : value; }
}
