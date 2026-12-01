default rel
global _start

section .data
    __div_zero_msg: db "ArithmeticException: / by zero", 10
    __div_zero_len: equ $ - __div_zero_msg
    __lbl_v_max: db "max="
    __lbl_v_max_len: equ $ - __lbl_v_max
    __lbl_v_wrapped: db "wrapped="
    __lbl_v_wrapped_len: equ $ - __lbl_v_wrapped
    __lbl_v_mask: db "mask="
    __lbl_v_mask_len: equ $ - __lbl_v_mask
    __lbl_v_shifted: db "shifted="
    __lbl_v_shifted_len: equ $ - __lbl_v_shifted

section .bss
    __numbuf: resb 32
    alignb 4
    v_max: resd 1
    alignb 4
    v_wrapped: resd 1
    alignb 4
    v_mask: resd 1
    alignb 4
    v_shifted: resd 1

section .text
__print_i64:
    lea rsi, [__numbuf + 31]
    mov byte [rsi], 10
    xor r8d, r8d
    test rax, rax
    jns .pos
    mov r8d, 1
    neg rax
.pos:
    mov rcx, 10
.loop:
    xor edx, edx
    div rcx
    add dl, '0'
    dec rsi
    mov [rsi], dl
    test rax, rax
    jnz .loop
    test r8d, r8d
    jz .write
    dec rsi
    mov byte [rsi], '-'
.write:
    lea rdx, [__numbuf + 32]
    sub rdx, rsi
    mov eax, 1
    mov edi, 1
    syscall
    ret

__div_zero:
    mov eax, 1
    mov edi, 2
    lea rsi, [__div_zero_msg]
    mov edx, __div_zero_len
    syscall
    mov rax, 60
    mov rdi, 1
    syscall

_start:
    ; int max
    mov ebx, 2147483647
    mov dword [v_max], ebx
    ; int wrapped
    mov ebx, dword [v_max]
    mov esi, 1
    add ebx, esi
    mov dword [v_wrapped], ebx
    ; int mask
    mov ebx, 12
    not ebx
    mov esi, 20
    mov edi, 3
    or esi, edi
    and ebx, esi
    mov esi, 7
    xor ebx, esi
    mov dword [v_mask], ebx
    ; int shifted
    mov ebx, dword [v_mask]
    mov esi, 2
    mov ecx, esi
    and ecx, 31
    shl ebx, cl
    mov dword [v_shifted], ebx
    mov eax, 1
    mov edi, 1
    lea rsi, [__lbl_v_max]
    mov edx, __lbl_v_max_len
    syscall
    movsxd rax, dword [v_max]
    call __print_i64
    mov eax, 1
    mov edi, 1
    lea rsi, [__lbl_v_wrapped]
    mov edx, __lbl_v_wrapped_len
    syscall
    movsxd rax, dword [v_wrapped]
    call __print_i64
    mov eax, 1
    mov edi, 1
    lea rsi, [__lbl_v_mask]
    mov edx, __lbl_v_mask_len
    syscall
    movsxd rax, dword [v_mask]
    call __print_i64
    mov eax, 1
    mov edi, 1
    lea rsi, [__lbl_v_shifted]
    mov edx, __lbl_v_shifted_len
    syscall
    movsxd rax, dword [v_shifted]
    call __print_i64
    mov rax, 60
    xor rdi, rdi
    syscall
