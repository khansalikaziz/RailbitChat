package com.railbit.railbitchat.api;

import com.railbit.railbitchat.models.*;
import com.railbit.railbitchat.response.ApiResponse;
import com.railbit.railbitchat.response.GroupDto;
import com.railbit.railbitchat.response.OtpResponse;
import com.railbit.railbitchat.response.UploadResponse;
import java.util.List;
import java.util.Map;

import okhttp3.MultipartBody;
import retrofit2.Call;
import retrofit2.http.*;

public interface ApiService {

    @Headers("Cache-Control: no-cache")
    @HEAD("")  // Empty path for base URL
    Call<Void> warmup();


    @GET("api/users/search")
    Call<List<User>> searchUsers(@Query("query") String query);
    @POST("/api/auth/send-otp")
    Call<OtpResponse> sendOtp(@Body Map<String, String> request);


    @POST("api/auth/verify-otp")
    Call<AuthResponse> verifyOtp(@Body Map<String, String> request);

//    @POST("api/auth/register")
//    Call<AuthResponse> register(@Body Map<String, String> request);

    @POST("api/auth/register")
    Call<AuthResponse> register(@Body RegisterRequest request);


    // ============ USER APIs ============
    @GET("api/users/me")
    Call<User> getCurrentUser();

    @GET("api/users/{userId}")
    Call<User> getUserById(@Path("userId") Long userId);

    @PUT("api/users/{userId}")
    Call<User> updateProfile(@Path("userId") Long userId, @Body User user);

    @Multipart
    @POST("api/users/{userId}/profile-picture")
    Call<Map<String, String>> uploadProfilePicture(
            @Path("userId") Long userId,
            @Part MultipartBody.Part file
    );

    @POST("api/users/{userId}/online-status")
    Call<Void> updateOnlineStatus(
            @Path("userId") Long userId,
            @Query("isOnline") boolean isOnline
    );

    @GET("api/users/{userId}/contacts")
    Call<List<User>> getContacts(@Path("userId") Long userId);

    @POST("api/users/{userId}/contacts")
    Call<Void> addContact(
            @Path("userId") Long userId,
            @Query("phoneNumber") String phoneNumber
    );

    @POST("api/users/{userId}/sync-contacts")
    Call<List<User>> syncContacts(
            @Path("userId") Long userId,
            @Body List<String> phoneNumbers
    );

    // ============ CHAT APIs ============
    @POST("api/chats")
    Call<Chat> createOrGetChat(
            @Query("user1Id") Long user1Id,
            @Query("user2Id") Long user2Id
    );

    @GET("api/chats/user/{userId}")
    Call<List<Chat>> getUserChats(@Path("userId") Long userId);

    @DELETE("api/chats/{chatId}")
    Call<Void> deleteChat(@Path("chatId") Long chatId);

    // ============ MESSAGE APIs ============
    @Multipart
    @POST("api/messages/upload")
    Call<Map<String, String>> uploadMedia(
            @Part MultipartBody.Part file,
            @Query("type") String type
    );

    @GET("api/messages/chat/{chatId}")
    Call<List<Message>> getChatMessages(@Path("chatId") Long chatId);



    @DELETE("api/messages/{messageId}")
    Call<Void> deleteMessage(@Path("messageId") Long messageId);



    @GET("api/groups/user/{userId}")
    Call<List<GroupDto>> getUserGroups(@Path("userId") Long userId);

    @GET("api/groups/{groupId}")
    Call<Group> getGroupById(
            @Path("groupId") Long groupId,
            @Query("userId") Long userId
    );

    @POST("api/groups/{groupId}/messages/mark-read")
    Call<ApiResponse> markGroupMessagesAsRead(
            @Path("groupId") Long groupId,
            @Query("userId") Long userId
    );


    @PUT("api/groups/{groupId}")
    Call<Group> updateGroup(@Path("groupId") Long groupId, @Body Group group);

    @Multipart
    @POST("api/groups/{groupId}/icon")
    Call<Map<String, String>> uploadGroupIcon(
            @Path("groupId") Long groupId,
            @Part MultipartBody.Part file
    );

    @POST("api/groups/{groupId}/members")
    Call<Group> addMembers(
            @Path("groupId") Long groupId,
            @Body List<Long> userIds
    );

    @GET("api/groups/{groupId}/is-admin")
    Call<Boolean> isMemberAdmin(
            @Path("groupId") Long groupId,
            @Query("userId") Long userId
    );

    @DELETE("api/groups/{groupId}")
    Call<Void> deleteGroup(@Path("groupId") Long groupId);

    // ============ CALL APIs ============


    @GET("api/calls/history/{userId}")
    Call<List<CallHistory>> getCallHistory(@Path("userId") Long userId);

    @POST("api/calls/{callId}/status")
    Call<Void> updateCallStatus(
            @Path("callId") Long callId,
            @Query("status") String status
    );

    @POST("api/groups")
    Call<Group> createGroup(@Body Group group, @Query("creatorId") Long creatorId);

    @GET("api/groups/{groupId}/members")
    Call<List<User>> getGroupMembers(@Path("groupId") Long groupId);

    @DELETE("api/groups/{groupId}/members/{userId}")
    Call<Void> removeMember(@Path("groupId") Long groupId, @Path("userId") Long userId);

    @POST("api/groups/{groupId}/admins/{userId}")
    Call<Void> makeAdmin(@Path("groupId") Long groupId, @Path("userId") Long userId);

    @DELETE("api/groups/{groupId}/admins/{userId}")
    Call<Void> removeAdmin(@Path("groupId") Long groupId, @Path("userId") Long userId);

    @GET("api/groups/{groupId}/messages")
    Call<List<Message>> getGroupMessages(@Path("groupId") Long groupId);

    @Multipart
    @POST("api/app/upload")
    Call<UploadResponse> uploadDocument(@Part MultipartBody.Part file);

    @PUT("api/chats/{chatId}/read/{userId}")
    Call<Void> markChatMessagesRead(@Path("chatId") long chatId, @Path("userId") long userId);


    @PUT("api/chats/{groupId}/read/{userId}")
    Call<Void> markGroupChatMessagesRead(@Path("groupId") long groupId, @Path("userId") long userId);


    @GET("api/groups/{groupId}/non-members")
    Call<List<User>> getNonGroupMember(
            @Path("groupId") Long groupId,
            @Query("userId") Long userId,
            @Query("searchQuery") String searchQuery
    );

    // Auth Response Model
    class AuthResponse {
        private String token;
        private User user;

        public String getToken() { return token; }
        public void setToken(String token) { this.token = token; }

        public User getUser() { return user; }
        public void setUser(User user) { this.user = user; }
    }
}

