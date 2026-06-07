package com.example.evotingsystem.api;

import com.example.evotingsystem.models.ApiResponse;
import com.example.evotingsystem.models.Candidate;
import com.example.evotingsystem.models.Election;
import com.example.evotingsystem.models.LoginRequest;
import com.example.evotingsystem.models.LoginResponse;
import com.example.evotingsystem.models.User;

import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Path;
import retrofit2.http.Query;

public interface ApiService {

    // ========== AUTHENTICATION ==========
    @POST("api/auth/login")
    Call<ApiResponse<LoginResponse>> login(@Body LoginRequest request);

    @POST("api/auth/register")
    Call<ApiResponse<User>> register(@Body User user);

    // ========== REGISTRATION ENDPOINTS ==========
    @POST("api/registration/verify-identity")
    Call<ApiResponse<Map<String, Object>>> verifyIdentity(@Body Map<String, Object> request);

    @POST("api/registration/issue-token")
    Call<ApiResponse<Map<String, Object>>> issueAnonymousToken(@Body Map<String, Object> request);

    @POST("api/registration/validate-token")
    Call<ApiResponse<Map<String, Object>>> validateAnonymousToken(@Body Map<String, Object> request);

    @POST("api/registration/blind-sign")
    Call<ApiResponse<Map<String, Object>>> performBlindSigning(@Body Map<String, Object> request);

    // ========== ELECTIONS ==========
    @GET("api/elections")
    Call<ApiResponse<List<Election>>> getElections();

    @POST("api/elections")
    Call<ApiResponse<Election>> createElection(@Body Election election);

    @POST("api/elections/{id}/open")
    Call<ApiResponse<Election>> openElection(@Path("id") Long electionId);

    @POST("api/elections/{id}/close")
    Call<ApiResponse<Election>> closeElection(@Path("id") Long electionId);

    @DELETE("api/elections/{id}")
    Call<ApiResponse<String>> deleteElection(@Path("id") Long electionId);

    @GET("api/elections/{id}")
    Call<ApiResponse<Election>> getElectionById(@Path("id") Long electionId);

    // ========== THRESHOLD ENDPOINTS ==========
    @GET("api/elections/{id}/threshold-status")
    Call<ApiResponse<Map<String, Object>>> getThresholdStatus(@Path("id") Long electionId);

    @POST("api/elections/{id}/trigger-threshold")
    Call<ApiResponse<Map<String, Object>>> triggerThresholdDecryption(@Path("id") Long electionId);

    @GET("api/elections/awaiting-threshold")
    Call<ApiResponse<List<Election>>> getElectionsAwaitingThreshold();

    @GET("api/elections/published-results")
    Call<ApiResponse<List<Election>>> getPublishedResults();

    @GET("api/elections/{id}/tally")
    Call<ApiResponse<Map<String, Object>>> getTallyResults(@Path("id") Long electionId);

    // ========== TRUSTEE ENDPOINTS ==========
    @GET("api/trustee/my-share")
    Call<ApiResponse<Map<String, Object>>> getMyShare(@Query("electionId") Long electionId);

    @POST("api/trustee/provide-share")
    Call<ApiResponse<Map<String, Object>>> provideShare(@Body Map<String, String> request);

    @GET("api/trustee/elections")
    Call<ApiResponse<Map<String, Object>>> getMyElections();

    // ========== THRESHOLD CRYPTO ENDPOINTS ==========
    @POST("api/threshold/generate-keys")
    Call<Map<String, Object>> generateThresholdKeys(
            @Query("trustees") int trustees,
            @Query("threshold") int threshold,
            @Query("electionId") Long electionId);

    @POST("api/threshold/election/{electionId}/tally")
    Call<Map<String, Object>> performThresholdTally(
            @Path("electionId") Long electionId,
            @Body Map<String, String> trusteeShares);

    @GET("api/threshold/election/{electionId}/readiness")
    Call<Map<String, Object>> getTallyReadiness(@Path("electionId") Long electionId);

    @POST("api/threshold/verify-share")
    Call<Map<String, Object>> verifyTrusteeShare(@Body Map<String, Object> request);

    @GET("api/threshold/status")
    Call<Map<String, Object>> getDecryptionStatus(@Query("electionId") Long electionId);

    // ========== CANDIDATES ==========
    @GET("api/candidates/election/{electionId}")
    Call<ApiResponse<List<Candidate>>> getCandidatesByElection(@Path("electionId") Long electionId);

    @POST("api/candidates")
    Call<ApiResponse<Candidate>> addCandidate(@Body Candidate candidate);

    @DELETE("api/candidates/{candidateId}")
    Call<ApiResponse<String>> deleteCandidate(@Path("candidateId") Long candidateId);

    // ========== SECURE VOTING ENDPOINTS ==========
    @POST("api/secure-votes")
    Call<ApiResponse<Map<String, Object>>> castSecureVote(@Body Map<String, Object> request);

    // ========== VERIFICATION ==========
    @GET("api/verification/vote/{trackingCode}")
    Call<Map<String, Object>> verifyVote(@Path("trackingCode") String trackingCode);

    @GET("api/verification/bulletin-board/{electionId}")
    Call<Map<String, Object>> getBulletinBoard(@Path("electionId") Long electionId);

    // ========== ELECTION OFFICER ENDPOINTS ==========
    @GET("api/officer/dashboard/stats")
    Call<ApiResponse<Map<String, Object>>> getOfficerStats();

    @GET("api/officer/token-analytics")
    Call<ApiResponse<Map<String, Object>>> getTokenAnalytics();

    // ========== ZKP ENDPOINTS ==========
    @POST("api/zkp/verify-vote-validity")
    Call<ApiResponse<Map<String, Object>>> verifyVoteValidity(@Body Map<String, Object> request);

    // ========== HSM ENDPOINTS ==========
    @GET("api/hsm/health")
    Call<ApiResponse<Map<String, Object>>> hsmHealthCheck();

    // ========== MONITORING ENDPOINTS ==========
    @GET("api/monitoring/metrics")
    Call<ApiResponse<Map<String, Object>>> getMetricsSnapshot();

    // ========== PUBLIC KEY ENDPOINT ==========
    @GET("api/elections/public-key")
    Call<Map<String, String>> getPublicKey();

    // ========== TEST ENDPOINTS ==========
    @GET("api/test/health")
    Call<Map<String, Object>> testHealth();

    // ========== DKG ENDPOINTS ==========
    @POST("api/dkg/election/{electionId}/initialize")
    Call<Map<String, Object>> initializeDKG(
            @Path("electionId") Long electionId,
            @Query("trustees") int trustees,
            @Query("threshold") int threshold);

    @POST("api/dkg/trustee/{trusteeId}/submit-shares")
    Call<Map<String, Object>> submitDkgShares(
            @Path("trusteeId") String trusteeId,
            @Body Map<String, Object> request);

    @GET("api/dkg/election/{electionId}/status")
    Call<Map<String, Object>> getDkgStatus(@Path("electionId") Long electionId);

    @POST("api/dkg/election/{electionId}/reconstruct-public-key")
    Call<Map<String, Object>> reconstructPublicKey(@Path("electionId") Long electionId);

    @POST("api/threshold/generate-keys-hybrid")
    Call<Map<String, Object>> generateThresholdKeysHybrid(
            @Query("trustees") int trustees,
            @Query("threshold") int threshold,
            @Query("electionId") Long electionId,
            @Query("useDKG") boolean useDKG);
    // Trustee Management
    @POST("api/trustee-management/create-map")
    Call<ApiResponse<Map<String, Object>>> createTrustee(@Body Map<String, Object> request);

    @GET("api/trustee-management/election/{electionId}/map")
    Call<ApiResponse<List<Map<String, Object>>>> getTrusteesByElection(@Path("electionId") Long electionId);

    @PUT("api/trustee-management/{trusteeId}")
    Call<ApiResponse<Map<String, Object>>> updateTrustee(@Path("trusteeId") Long trusteeId,
                                                         @Body Map<String, Object> request);

    @DELETE("api/trustee-management/{trusteeId}")
    Call<ApiResponse<Void>> deleteTrustee(@Path("trusteeId") Long trusteeId);

    @POST("api/trustee-management/election/{electionId}/setup-threshold")
    Call<ApiResponse<Map<String, Object>>> setupThreshold(@Path("electionId") Long electionId,
                                                          @Query("threshold") int threshold);

    @GET("api/trustee-management/election/{electionId}/threshold-readiness")
    Call<ApiResponse<Map<String, Object>>> getThresholdReadiness(@Path("electionId") Long electionId);

    // ✅ NEW: Simple share verification
    @POST("api/trustee/verify-share-simple")
    Call<ApiResponse<Map<String, Object>>> verifyShareSimple(@Body Map<String, String> request);


    // ✅ ELECTION OFFICER DKG CLEANUP ENDPOINTS
    @GET("api/officer/dkg-cleanup/election/{electionId}/check")
    Call<ApiResponse<Map<String, Object>>> checkDkgIssues(@Path("electionId") Long electionId);

    @POST("api/officer/dkg-cleanup/election/{electionId}/clean")
    Call<ApiResponse<Map<String, Object>>> cleanDkgData(@Path("electionId") Long electionId);

    @POST("api/officer/dkg-cleanup/election/{electionId}/clean-shares")
    Call<ApiResponse<Map<String, Object>>> cleanSharesOnly(@Path("electionId") Long electionId);

    // Election Reset endpoints
    @POST("officer/election-reset/{electionId}/reset-to-created")
    Call<ApiResponse<Map<String, Object>>> resetElectionToCreated(@Path("electionId") Long electionId);

    @POST("officer/election-reset/{electionId}/delete-dkg-trustees")
    Call<ApiResponse<Map<String, Object>>> deleteDkgTrustees(@Path("electionId") Long electionId);

    @POST("officer/election-reset/{electionId}/force-manual-mode")
    Call<ApiResponse<Map<String, Object>>> forceManualMode(@Path("electionId") Long electionId);
}