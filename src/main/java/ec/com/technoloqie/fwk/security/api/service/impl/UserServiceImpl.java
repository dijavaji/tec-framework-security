package ec.com.technoloqie.fwk.security.api.service.impl;

import java.util.Arrays;
import java.util.Collection;
import java.util.Date;
import java.util.Optional;

import org.apache.commons.lang3.StringUtils;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ec.com.technoloqie.fwk.security.api.commons.exception.AuthWSException;
import ec.com.technoloqie.fwk.security.api.commons.exception.FwkSecurityException;
import ec.com.technoloqie.fwk.security.api.dto.AuthCredential;
import ec.com.technoloqie.fwk.security.api.dto.JWTAuthResponse;
import ec.com.technoloqie.fwk.security.api.dto.SignUpDto;
import ec.com.technoloqie.fwk.security.api.dto.UserDto;
import ec.com.technoloqie.fwk.security.api.dto.UserUpdateDto;
import ec.com.technoloqie.fwk.security.api.entity.Person;
import ec.com.technoloqie.fwk.security.api.entity.User;
import ec.com.technoloqie.fwk.security.api.entity.UserDetailsImpl;
import ec.com.technoloqie.fwk.security.api.entity.UserType;
import ec.com.technoloqie.fwk.security.api.mapper.PersonMapper;
import ec.com.technoloqie.fwk.security.api.mapper.UserMapper;
import ec.com.technoloqie.fwk.security.api.repository.IPersonRepository;
import ec.com.technoloqie.fwk.security.api.repository.IUserRepository;
import ec.com.technoloqie.fwk.security.api.repository.IUserTypeRepository;
import ec.com.technoloqie.fwk.security.api.service.IUserService;
import ec.com.technoloqie.fwk.security.api.service.impl.JwtService.TokenSubject;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class UserServiceImpl implements IUserService{
	
	private IUserRepository userRepository;
	private IPersonRepository personRepo;
	private IUserTypeRepository userTypeRepo;
    private PasswordEncoder passwordEncoder;
	//private AuthenticationManager authenticationManager;
    private JwtService jwtTokenUtils;
    private CustomUserDetailsServiceImpl userDetailsService;
	
	public UserServiceImpl(IUserRepository userRepository, IPersonRepository personRepo, IUserTypeRepository userTypeRepo,
			PasswordEncoder passwordEncoder, AuthenticationManager authenticationManager, JwtService jwtTokenUtils,
			CustomUserDetailsServiceImpl userDetailsService) {
		this.userRepository = userRepository;
		this.personRepo = personRepo;
		this.userTypeRepo = userTypeRepo;
		this.passwordEncoder = passwordEncoder;
		//this.authenticationManager = authenticationManager;
		this.jwtTokenUtils = jwtTokenUtils;
		this.userDetailsService = userDetailsService;
	}
	
	
	@Override
	@Transactional(readOnly = true)
	public Collection<UserDto> getListUsers() {
		return null;
	}

	@Override
	@Transactional
	public UserDto createUser(SignUpDto signUpDto) {
		// add check for username exists in a DB
        if(userRepository.existsByUsername(signUpDto.getUsername())){
           throw new AuthWSException("\"Username is already taken!\"");
        }

        // add check for email exists in DB
        if(userRepository.existsByEmail(signUpDto.getEmail())){
        	throw new AuthWSException("Email is already taken!"); 
        }
        //save user
		try {
			signUpDto.setPassword(passwordEncoder.encode(signUpDto.getPassword())); 
			Optional<UserType> userType = userTypeRepo.findByName("user");
			User user = UserMapper.mapToUser(signUpDto);
			user.setUserType(userType.get());
			log.info("inserta usuario {}", user.getUsername());
			User newUser = userRepository.save(user);
			Person person = PersonMapper.mapToPerson(signUpDto.getPerson());
			person.setCreatedBy(signUpDto.getCreatedBy());
			person.setUser(newUser);
			newUser.setPerson(personRepo.save(person));
			return UserMapper.mapToUserDto(newUser);
		}catch(Exception e) {
			log.error("Error al momento de crear usuario ", e);
			throw new AuthWSException("Error al momento de crear usuario",e);
		}
	}

	@Override
	public JWTAuthResponse login(AuthCredential loginDto) throws AuthWSException {
		
		//User user = this.userRepository.findByUsernameOrEmail(loginDto.getEmail(), loginDto.getEmail()).orElseThrow(() ->new AuthWSException("Usuario no registrado: "+ loginDto.getEmail()));
		UserDetailsImpl user = this.userDetailsService.loadUserByUsername(loginDto.getEmail());
		
		if(!passwordEncoder.matches(loginDto.getPassword(), user.getPassword())) {
			throw new AuthWSException("Usuario o clave no valido");
		}
		
		//Set<GrantedAuthority> authorities  = new HashSet<GrantedAuthority>();
		//authorities.add(new SimpleGrantedAuthority(user.getUserType().getName()));
		
		//Authentication authentication = this.authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(loginDto.getEmail(), loginDto.getPassword(), authorities));
		Authentication authentication = this.jwtTokenUtils.getAuthentication(user);
		SecurityContextHolder.getContext().setAuthentication(authentication);
        
		//String token = this.jwtTokenUtils.createToken(user.getUsername(), loginDto.getEmail(), user.getUserType().getId()); //JwtTokenUtils.generateToken(authentication);
		String token = this.jwtTokenUtils.createToken(new TokenSubject(user.getId(), user.getBusiness().getId().intValue(), user.getUsername(), loginDto.getEmail(), user.getUserType().getId(),  Arrays.asList(user.getUserType().getCode()))); 
		//TODO insertar token en redis con vencimiento en segundos
        String tokenRefresh = jwtTokenUtils.signRefreshToken(user.getUsername());

        return new JWTAuthResponse(token, tokenRefresh);
	}


	@Override
	public UserDto getUserByUsernameOrEmail(String username, String email) throws AuthWSException {
		User user = userRepository.findByUsernameOrEmail(username, email)
                .orElseThrow(() -> new AuthWSException(" Usuario o mail incorrectos: "+ username + email));	//Usuario no registrado
		return UserMapper.mapToUserDto(user);
	}


	@Override
	public UserDto updateUser(UserUpdateDto userDto, String username) throws FwkSecurityException {
		
		User userFound = this.userRepository.findByUsername(username).orElseThrow(()-> new FwkSecurityException("Error el usuario no existe")); //tenemos que comprobar si con la identificación dada existe en la db o no
		if(StringUtils.isNotBlank(userDto.getCurrentPassword()) && StringUtils.isNotBlank(userDto.getNewPassword())) {
			boolean passwordSucess = passwordEncoder.matches(userDto.getCurrentPassword(), userFound.getPass());
			log.info("actualixo {} consulta {}", passwordSucess, userFound);
			
			if(!passwordSucess) throw new FwkSecurityException("Error contrase\u00f1a incorrecta");
			
			userFound.setPass(passwordEncoder.encode(userDto.getNewPassword()));
		}else {
			//User existCustomer = this.userRepository.findByUsername(username).orElseThrow(()-> new FwkSecurityException("Error el usuario no existe")); //tenemos que comprobar si con la identificación dada existe en la db o no
			userFound.setStatus(userDto.getStatus() != null ? userDto.getStatus() : userFound.getStatus());
			userFound.setEmail(StringUtils.isNotBlank(userDto.getEmail())? userDto.getEmail() : userFound.getEmail());
			//this.userRepository.save(userFound);
			//return UserMapper.mapToUserDto(existCustomer);
		}
		userFound.setModifiedBy(userDto.getModifiedBy());
		userFound.setModifiedDate(new Date());
		User updateUser = this.userRepository.save(userFound);
		return UserMapper.mapToUserDto(updateUser);
	}


	@Override
	public UserDto getUserById(String authHeader) throws AuthWSException {
		
		try {
		
			String token = authHeader.substring(7);
			int userId = Integer.parseInt(jwtTokenUtils.getUid(token));
			//log.info("busqueda de usuario {} consulta {}",jwtTokenUtils.getUid(token), userId);
			Long businessId = this.jwtTokenUtils.getBusinessId(token);
			
			User user = userRepository.findByIdAndBusinessId(userId, businessId)
			        .orElseThrow(() -> new AuthWSException(" Usuario incorrecto: "+ userId));	//Usuario no registrado
					return UserMapper.mapToUserDto(user);
		}catch(Exception e) {
			log.error("Error al momento de consultar ", e);
			throw new AuthWSException("Error al momento de consultar",e);
		}
				
	}

	
}