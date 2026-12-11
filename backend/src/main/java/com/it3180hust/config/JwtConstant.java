package com.it3180hust.config;

/**
 * JWT constants that are not secret.
 * The signing secret is configured via the {@code app.jwt.secret} property
 * (environment variable {@code JWT_SECRET}) and is no longer hardcoded here.
 */
public class JwtConstant {
    public static final String JWT_HEADER="Authorization";
}
