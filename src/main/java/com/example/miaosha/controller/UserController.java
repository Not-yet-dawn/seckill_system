package com.example.miaosha.controller;

import com.example.miaosha.entity.User;
import com.example.miaosha.service.UserService;
import com.example.miaosha.dto.LoginDTO;
import com.example.miaosha.dto.RegisterDTO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.servlet.http.HttpSession;

@Controller
@RequestMapping("/user")
public class UserController {

    @Autowired
    private UserService userService;

    /**
     * 跳转到登录页面
     */
    @GetMapping("/login")
    public String loginPage() {
        return "login";
    }

    /**
     * 处理登录请求
     */
    @PostMapping("/login")
    public String login(LoginDTO loginDTO, HttpSession session, Model model, RedirectAttributes redirectAttributes) {
        try {
            User user = userService.login(loginDTO);
            // 登录成功，将用户信息存入session
            session.setAttribute("currentUser", user);
            redirectAttributes.addFlashAttribute("message", "登录成功！");
            return "redirect:/";
        } catch (Exception e) {
            model.addAttribute("error", e.getMessage());
            return "login";
        }
    }

    /**
     * 跳转到注册页面
     */
    @GetMapping("/register")
    public String registerPage() {
        return "register";
    }

    /**
     * 处理注册请求
     */
    @PostMapping("/register")
    public String register(RegisterDTO registerDTO, Model model) {
        try {
            User user = userService.register(registerDTO);
            model.addAttribute("message", "注册成功，请登录！");
            return "login";
        } catch (Exception e) {
            model.addAttribute("error", e.getMessage());
            return "register";
        }
    }

    /**
     * 用户退出
     */
    @GetMapping("/logout")
    public String logout(HttpSession session, RedirectAttributes redirectAttributes) {
        session.removeAttribute("currentUser");
        redirectAttributes.addFlashAttribute("message", "已退出登录");
        return "redirect:/user/login";
    }
}