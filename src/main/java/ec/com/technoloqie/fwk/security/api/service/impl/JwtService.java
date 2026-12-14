package ec.com.technoloqie.fwk.security.api.service.impl;

import java.security.Key;
import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;

import javax.crypto.SecretKey;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import ec.com.technoloqie.fwk.security.api.commons.AuthWSConstants;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.UnsupportedJwtException;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;


@Service
public class JwtService {
	
	/** Datos del usuario que viajan en el token. Todo viene de la BD, nunca del cliente. */
    public record TokenSubject(Integer userId,
                               Integer businessId,
                               String username,
                               String email,
                               Integer userTypeId,
                               List<String> roleCodes) {}
	
	private static final Logger logger = LoggerFactory.getLogger(JwtService.class);

    @Value("${ec.com.technoloqie.fwk.security.jwt.acces.token.secret}")
    private String ACCES_TOKEN_SECRET;

    @Value("${ec.com.technoloqie.fwk.security.jwt.expiration-milliseconds}")
    private long jwtExpirationDate;
    //private final static long ACCES_TOKEN_VALIDITY_SECONDS= 1800;//30min  //2592000 30dias*24horasx3600s
    
    // generate JWT token
    /*public String generateToken(Authentication authentication){
    	 String username = authentication.getName();

         Date currentDate = new Date();

         Date expireDate = new Date(currentDate.getTime() + jwtExpirationDate);

        String token = Jwts.builder()
                .setSubject(username)
                .setIssuedAt(new Date())
                .setExpiration(expireDate)
                .signWith(key())
                .compact();
        return token;
    }*/
    
    public String createToken(String nombre, String email, Integer roles) {
		long expirationTime = jwtExpirationDate * 1000;
		//Date expirationDate = new Date(System.currentTimeMillis() + expirationTime);
    	Date expirationDate = new Date(System.currentTimeMillis() + expirationTime);
		Map< String, Object> extra = new HashMap<>();
		extra.put("username", nombre);
		extra.put("email", email);
		extra.put("roles", roles);
		
		return Jwts.builder()
				.setSubject(email)
				.setIssuedAt(new Date())
				.setIssuer(AuthWSConstants.JWT_ISSUER)
				.setAudience(AuthWSConstants.JWT_AUDIENCE)
				.setExpiration(expirationDate) //.addClaims(extra).signWith(Keys.hmacShaKeyFor(jwtSecret.getBytes())).compact();
				.addClaims(extra).signWith(key()).compact();
		
	}
    
    public String createToken(TokenSubject u) {
    	Objects.requireNonNull(u.userId(), "userId");
        Objects.requireNonNull(u.businessId(), "businessId");
        Objects.requireNonNull(u.username(), "username");
        Objects.requireNonNull(u.email(), "email");
        if (u.roleCodes() == null || u.roleCodes().isEmpty()) {
            throw new IllegalArgumentException("El usuario no tiene roleCodes (USERTYPE.CODE)");
        }
    	
    	long expirationTime = jwtExpirationDate * 1000;
    	Date expirationDate = new Date(System.currentTimeMillis() + expirationTime);
		Map< String, Object> extra = new HashMap<>();
		extra.put("uid", u.userId());
		extra.put("bid", u.businessId());
		extra.put("username", u.username());
		extra.put("email", u.email());
		extra.put("roles", u.roleCodes);
		
		String subject = String.valueOf(u.userId());
		Clock clock = Clock.systemDefaultZone();
		Instant now = clock.instant();
		
		return Jwts.builder()
				.setSubject(subject)
				.setId(UUID.randomUUID().toString())  // jti
				.setIssuedAt(Date.from(now))
				.setIssuer(AuthWSConstants.JWT_ISSUER)
				.setAudience(AuthWSConstants.JWT_AUDIENCE)
				.setExpiration(expirationDate) //.addClaims(extra).signWith(Keys.hmacShaKeyFor(jwtSecret.getBytes())).compact();
				.addClaims(extra)
				.signWith(key()).compact();
    }
    
    public String signRefreshToken(String userId) {
    	//agrego vencimiento de 1h
    	long expirationTime = (jwtExpirationDate + 3600) * 1000;
		//Date expirationDate = new Date(System.currentTimeMillis() + expirationTime);
    	Date expirationDate = new Date(System.currentTimeMillis() + expirationTime);
		Map< String, Object> extra = new HashMap<>();
		//extra.put("nombre", nombre);
		//extra.put("email", email);
		//extra.put("userType", 1);
		
		return Jwts.builder()
				.setSubject(userId)
				.setIssuedAt(new Date())
				.setIssuer(AuthWSConstants.JWT_ISSUER)
				.setAudience(AuthWSConstants.JWT_AUDIENCE)
				.setExpiration(expirationDate) //.addClaims(extra).signWith(Keys.hmacShaKeyFor(jwtSecret.getBytes())).compact();
				.addClaims(extra).signWith(key()).compact();
    }

    private Key key(){
        return Keys.hmacShaKeyFor(
                Decoders.BASE64.decode(ACCES_TOKEN_SECRET)
        );
    }

    // validate Jwt token
    public boolean validateToken(String token){
        try{
            Jwts.parser()
                    .setSigningKey(key())
                    .build()
                    .parse(token);
            return true;
        } catch (MalformedJwtException e) {
            logger.error("Invalid JWT token: {}", e.getMessage());
        } catch (ExpiredJwtException e) {
            logger.error("JWT token is expired: {}", e.getMessage());
        } catch (UnsupportedJwtException e) {
            logger.error("JWT token is unsupported: {}", e.getMessage());
        } catch (IllegalArgumentException e) {
            logger.error("JWT claims string is empty: {}", e.getMessage());
        }
        return false;
    }
    
	public UsernamePasswordAuthenticationToken getAuthentication(UserDetails userDetails) {
		try {
			//Claims claims = Jwts.parserBuilder().setSigningKey(key()).build().parseClaimsJws(token).getBody();
			
			//String email = claims.getSubject();
			logger.info("************** {}",userDetails.getUsername());
			return new UsernamePasswordAuthenticationToken(userDetails, userDetails.getPassword(), userDetails.getAuthorities());
		}catch(JwtException e) {
			logger.error("Error al realizar autenticacion token incorrecto invalido o expirado.",e);
			return null;
		}
	}
	
    public String getUsername(String token) {
        return getClaims(token).get("username", String.class);
    }
    
    public Long getBusinessId(String token) {
        return getClaims(token).get("bid", Long.class);
    }
    
    public String getEmail(String token) {
        return getClaims(token).get("email", String.class);
    }
    
    public String getUid(String token) {
        return extractClaim(token, Claims::getSubject);
    }

    public boolean isTokenValid(String token, UserDetails userDetails) {
        final String username = getUsername(token);
        return username.equals(userDetails.getUsername()) && !isTokenExpired(token);
    }

    private boolean isTokenExpired(String token) {
        return extractClaim(token, Claims::getExpiration).before(new Date());
    }

    private <T> T extractClaim(String token, Function<Claims, T> claimsResolver) {
        Claims claims = Jwts.parser()
                .verifyWith(getSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
        return claimsResolver.apply(claims);
    }

    private SecretKey getSigningKey() {
        byte[] keyBytes = Decoders.BASE64.decode(ACCES_TOKEN_SECRET);
        return Keys.hmacShaKeyFor(keyBytes);
    }
    
    private Claims getClaims(String token) {
        return Jwts.parser().verifyWith(getSigningKey()).build().parseSignedClaims(token).getPayload();
    }

}
