package com.wsj.seckill.auth.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.wsj.seckill.auth.entity.User;
import com.wsj.seckill.auth.dto.RegisterRequestDTO;
import com.wsj.seckill.auth.dto.LoginRequestDTO;
import com.wsj.seckill.auth.dto.LoginResponseDTO;
import com.wsj.seckill.common.dto.ResultDTO;

public interface UserService extends IService<User> {
    ResultDTO<Void> register(RegisterRequestDTO requestDTO);
    ResultDTO<LoginResponseDTO> login(LoginRequestDTO requestDTO);
    ResultDTO<LoginResponseDTO> refreshToken(String refreshToken);

}