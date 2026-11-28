#define WIN32_LEAN_AND_MEAN
#include <windows.h>
#include <stdint.h>
#include <string.h>
#include <jni.h>

static HMODULE glfw_module;
static HWND (WINAPI *original_get_active_window)(void);

// This function is substituted only in GLFW's own import table. In particular,
// no other process, system DLL or file on disk is modified.
static HWND WINAPI owned_active_window(void)
{
    HWND window = original_get_active_window();
    DWORD process = 0;
    HMODULE owner = NULL;
    LONG_PTR procedure;
    if (!window) return NULL;
    GetWindowThreadProcessId(window, &process);
    if (process != GetCurrentProcessId()) return NULL;
    // The class procedure identifies this GLFW instance even if a window has
    // been subclassed. A same-process non-GLFW window must also be ignored.
    procedure = GetClassLongPtrW(window, GCLP_WNDPROC);
    if (!procedure || !GetModuleHandleExW(GET_MODULE_HANDLE_EX_FLAG_FROM_ADDRESS |
            GET_MODULE_HANDLE_EX_FLAG_UNCHANGED_REFCOUNT, (LPCWSTR)procedure, &owner)) return NULL;
    return owner == glfw_module ? window : NULL;
}

// Resolve by the actual exported address, not a DLL filename or version-specific
// machine-code offset. The target must be a loaded x64 PE image exporting GLFW.
__declspec(dllexport) int ceconomy_install_glfw_guard(void* poll_address)
{
    HMODULE module = NULL, self = NULL;
    BYTE* base;
    IMAGE_DOS_HEADER* dos;
    IMAGE_NT_HEADERS64* nt;
    IMAGE_DATA_DIRECTORY imports;
    IMAGE_IMPORT_DESCRIPTOR* descriptor;
    FARPROC active;
    if (!GetModuleHandleExW(GET_MODULE_HANDLE_EX_FLAG_FROM_ADDRESS |
            GET_MODULE_HANDLE_EX_FLAG_UNCHANGED_REFCOUNT, (LPCWSTR)poll_address, &module)) return 1;
    if ((void*)GetProcAddress(module, "glfwPollEvents") != poll_address) return 2;
    if (glfw_module) return glfw_module == module ? 0 : 3;
    base = (BYTE*)module;
    dos = (IMAGE_DOS_HEADER*)base;
    if (dos->e_magic != IMAGE_DOS_SIGNATURE || dos->e_lfanew <= 0) return 4;
    nt = (IMAGE_NT_HEADERS64*)(base + dos->e_lfanew);
    if (nt->Signature != IMAGE_NT_SIGNATURE || nt->OptionalHeader.Magic != IMAGE_NT_OPTIONAL_HDR64_MAGIC) return 4;
    imports = nt->OptionalHeader.DataDirectory[IMAGE_DIRECTORY_ENTRY_IMPORT];
    if (!imports.VirtualAddress || imports.Size < sizeof(IMAGE_IMPORT_DESCRIPTOR) ||
            imports.VirtualAddress >= nt->OptionalHeader.SizeOfImage ||
            imports.Size > nt->OptionalHeader.SizeOfImage - imports.VirtualAddress) return 5;
    active = GetProcAddress(GetModuleHandleW(L"user32.dll"), "GetActiveWindow");
    descriptor = (IMAGE_IMPORT_DESCRIPTOR*)(base + imports.VirtualAddress);
    for (; (BYTE*)(descriptor + 1) <= base + imports.VirtualAddress + imports.Size && descriptor->Name; descriptor++) {
        IMAGE_THUNK_DATA64* thunk;
        if (!descriptor->FirstThunk || descriptor->FirstThunk >= nt->OptionalHeader.SizeOfImage) continue;
        thunk = (IMAGE_THUNK_DATA64*)(base + descriptor->FirstThunk);
        for (; (BYTE*)(thunk + 1) <= base + nt->OptionalHeader.SizeOfImage && thunk->u1.Function; thunk++) {
            DWORD previous, ignored;
            if ((FARPROC)(uintptr_t)thunk->u1.Function != active) continue;
            // Keep our function alive as long as a native caller could retain it.
            if (!GetModuleHandleExW(GET_MODULE_HANDLE_EX_FLAG_FROM_ADDRESS |
                    GET_MODULE_HANDLE_EX_FLAG_PIN, (LPCWSTR)&owned_active_window, &self)) return 6;
            if (!VirtualProtect(&thunk->u1.Function, sizeof(void*), PAGE_READWRITE, &previous)) return 7;
            original_get_active_window = (HWND (WINAPI*)(void))active;
            glfw_module = module;
            InterlockedExchangePointer((PVOID volatile*)&thunk->u1.Function, (PVOID)&owned_active_window);
            if (!VirtualProtect(&thunk->u1.Function, sizeof(void*), previous, &ignored)) return 8;
            return 0;
        }
    }
    return 9;
}

JNIEXPORT jint JNICALL Java_com_ashley_ceconomy_client_GlfwWindowGuard_installNative
        (JNIEnv* env, jclass type, jlong poll_address)
{
    (void)env; (void)type;
    return ceconomy_install_glfw_guard((void*)(uintptr_t)poll_address);
}
