package com.swucjute.api.global.common;

public final class ApiPaths {

  public static final String API_V1 = "/api/v1";

  public static final String AUTH = API_V1 + "/auth";
  public static final String ADMIN = API_V1 + "/admin";
  public static final String MEMBERS = API_V1 + "/members";
  public static final String MY_CHURCH_REGISTRATIONS = MEMBERS + "/me/church-registration-requests";
  public static final String ADMIN_CHURCH_REGISTRATIONS =
      API_V1 + "/admin/church-registration-requests";
  public static final String WORSHIPS = API_V1 + "/worships";
  public static final String PLATFORMS = API_V1 + "/platforms";
  public static final String PLATFORM_ACTIVITIES = API_V1 + "/platform-activities";
  public static final String PLATFORM_ACTIVITY_COMMENTS = API_V1 + "/platform-activity-comments";
  public static final String HOME = API_V1 + "/home";

  private ApiPaths() {}
}
