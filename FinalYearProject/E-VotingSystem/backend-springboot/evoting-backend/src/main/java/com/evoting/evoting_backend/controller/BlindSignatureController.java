package com.evoting.evoting_backend.controller;

import com.evoting.evoting_backend.service.BlindSignatureService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigInteger;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/blind-signature")
@CrossOrigin(origins = "*")
public class BlindSignatureController {
    
    @Autowired
    private BlindSignatureService blindSignatureService;
    
    // Add this method to fix the second error
    @GetMapping("/public-key")
    public ResponseEntity<Map<String, String>> getPublicKey() {
        Map<String, String> response = new HashMap<>();
        BigInteger modulus = blindSignatureService.getPublicModulus();
        BigInteger exponent = blindSignatureService.getPublicExponent();
        
        response.put("publicKey", modulus.toString());
        response.put("publicExponent", exponent.toString());
        response.put("keyType", "RSA");
        response.put("keySize", Integer.toString(modulus.bitLength()));
        
        return ResponseEntity.ok(response);
    }
    
    // Add other endpoints as needed
    @GetMapping("/hsm-status")
    public ResponseEntity<Map<String, Object>> getHSMStatus() {
        return ResponseEntity.ok(blindSignatureService.getHSMStatus());
    }
    
    @PostMapping("/rotate-keys")
    public ResponseEntity<String> rotateKeys() {
        blindSignatureService.rotateHSMKeys();
        return ResponseEntity.ok("Keys rotated successfully");
    }
}