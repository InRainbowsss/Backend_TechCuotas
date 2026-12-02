package upc.demo.Service;

import upc.demo.Dto.LoginRequestDto;
import upc.demo.Dto.LoginResponseDto;

public interface AuthService {

    LoginResponseDto login(LoginRequestDto request);
}
