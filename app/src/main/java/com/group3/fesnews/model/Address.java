package com.group3.fesnews.model;

public class Address {
    private String houseNum;
    private String street;
    private String ward;
    private String district;
    private String province;

    public Address(String houseNum, String street, String ward, String district, String province) {
        this.houseNum = houseNum;
        this.street = street;
        this.ward = ward;
        this.district = district;
        this.province = province;
    }

    public String getHouseNum() {
        return houseNum;
    }

    public String getStreet() {
        return street;
    }

    public String getWard() {
        return ward;
    }

    public String getDistrict() {
        return district;
    }

    public String getProvince() {
        return province;
    }

    public void setHouseNum(String houseNum) {
        this.houseNum = houseNum;
    }

    public void setStreet(String street) {
        this.street = street;
    }

    public void setWard(String ward) {
        this.ward = ward;
    }

    public void setDistrict(String district) {
        this.district = district;
    }

    public void setProvince(String province) {
        this.province = province;
    }
}
