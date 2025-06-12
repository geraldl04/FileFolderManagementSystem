package dev.al.internship.entity;

public class ResponseUtil {

    //kte dhe apiresponse jane te gatshme ne dokumentin mbi apiresponses te derguar ne slack
    //<T> per te treguar qe generic type paramater pra e lejon er cdo lloj te dhene
    public static <T> ApiResponse<T> success(String message, T data, Object metadata) {
        return new ApiResponse<>("success", message, data, metadata);
    }

    public static <T> ApiResponse<T> error(String message, T data) {
        return new ApiResponse<>("error", message, data, null);
    }
}