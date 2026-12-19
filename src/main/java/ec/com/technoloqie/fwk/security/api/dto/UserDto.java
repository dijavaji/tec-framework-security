package ec.com.technoloqie.fwk.security.api.dto;

import java.util.Collection;

import com.fasterxml.jackson.annotation.JsonInclude;

import lombok.Data;

@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class UserDto {

	private Integer id;
	private String username;
	private String email;
	private boolean status;
	private Collection<String> roles;
	private String createdBy;
	private PersonDto person;
	private BusinessDto business;

}
