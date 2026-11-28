#define WIN32_LEAN_AND_MEAN
#define GLFW_INCLUDE_NONE
#include <windows.h>
#include <stdio.h>
#include <stdint.h>
#include <stdlib.h>
#include <wchar.h>
#include <GLFW/glfw3.h>

typedef int (*init_fn)(void);
typedef void (*terminate_fn)(void);
typedef void (*poll_fn)(void);
typedef void (*wait_fn)(double);
typedef GLFWwindow* (*create_fn)(int, int, const char*, GLFWmonitor*, GLFWwindow*);
typedef void (*hint_fn)(int, int);
typedef void (*destroy_fn)(GLFWwindow*);
typedef int (*install_fn)(void*);
typedef HWND (*hwnd_fn)(GLFWwindow*);
typedef int (*attribute_fn)(GLFWwindow*, int);

static LRESULT CALLBACK foreign_proc(HWND window, UINT message, WPARAM w, LPARAM l)
{
    if (message == WM_CLOSE) { DestroyWindow(window); PostQuitMessage(0); return 0; }
    return DefWindowProcW(window, message, w, l);
}

static int foreign_child(HANDLE output)
{
    WNDCLASSW type = {0};
    HWND window;
    MSG message;
    DWORD written;
    type.lpfnWndProc = foreign_proc;
    type.hInstance = GetModuleHandleW(NULL);
    type.lpszClassName = L"CEconomyForeignRegression";
    if (!RegisterClassW(&type)) return 20;
    window = CreateWindowExW(0, type.lpszClassName, L"CEconomy regression child",
                            WS_POPUP, 0, 0, 64, 64, NULL, NULL, type.hInstance, NULL);
    if (!window || !SetPropW(window, L"GLFW", (HANDLE)(uintptr_t)1)) return 21;
    if (!WriteFile(output, &window, sizeof(window), &written, NULL) || written != sizeof(window)) return 22;
    CloseHandle(output);
    while (GetMessageW(&message, NULL, 0, 0) > 0) { TranslateMessage(&message); DispatchMessageW(&message); }
    return 0;
}

static int cross_process(poll_fn poll, wait_fn wait)
{
    SECURITY_ATTRIBUTES security = {sizeof(security), NULL, TRUE};
    STARTUPINFOW startup = {sizeof(startup)};
    PROCESS_INFORMATION child = {0};
    HANDLE input, output;
    HWND window;
    DWORD read;
    wchar_t executable[32768], command[32768];
    int i, result = 0;
    if (!CreatePipe(&input, &output, &security, 0)) return 30;
    SetHandleInformation(input, HANDLE_FLAG_INHERIT, 0);
    GetModuleFileNameW(NULL, executable, 32768);
    swprintf_s(command, 32768, L"\"%s\" --foreign-child %llu", executable, (unsigned long long)(uintptr_t)output);
    if (!CreateProcessW(executable, command, NULL, NULL, TRUE, CREATE_NO_WINDOW, NULL, NULL, &startup, &child)) return 31;
    CloseHandle(output);
    if (!ReadFile(input, &window, sizeof(window), &read, NULL) || read != sizeof(window)) return 32;
    CloseHandle(input);
    if (!AttachThreadInput(GetCurrentThreadId(), child.dwThreadId, TRUE)) result = 33;
    else {
        SetActiveWindow(window);
        if (GetActiveWindow() != window) result = 34;
        else {
            puts("Exercising another process's active HWND through attached input queues");
            fflush(stdout);
            for (i = 0; i < 1000; i++) { poll(); wait(0.0001); }
        }
        AttachThreadInput(GetCurrentThreadId(), child.dwThreadId, FALSE);
    }
    PostMessageW(window, WM_CLOSE, 0, 0);
    if (WaitForSingleObject(child.hProcess, 5000) != WAIT_OBJECT_0) result = 35;
    CloseHandle(child.hThread); CloseHandle(child.hProcess);
    if (!result) puts("PASS: 1000 cross-process poll/wait pairs; child exited cleanly");
    return result;
}

int wmain(int argc, wchar_t** argv)
{
    HMODULE library;
    HWND foreign;
    GLFWwindow* owned;
    init_fn init;
    terminate_fn terminate;
    poll_fn poll;
    wait_fn wait;
    create_fn create;
    hint_fn hint;
    destroy_fn destroy;
    HMODULE guard = NULL;
    install_fn install = NULL;
    hwnd_fn hwnd;
    attribute_fn attribute;
    int i;
    SetErrorMode(SEM_FAILCRITICALERRORS | SEM_NOGPFAULTERRORBOX);
    if (argc == 3 && wcscmp(argv[1], L"--foreign-child") == 0)
        return foreign_child((HANDLE)(uintptr_t)_wcstoui64(argv[2], NULL, 10));
    if ((argc != 2 && argc != 3) || !(library = LoadLibraryW(argv[1]))) return 2;
    if (argc == 3) {
        guard = LoadLibraryW(argv[2]);
        install = guard ? (install_fn)GetProcAddress(guard, "ceconomy_install_glfw_guard") : NULL;
        if (!install || install((void*)GetProcAddress(library, "glfwPollEvents")) != 0 ||
                install((void*)GetProcAddress(library, "glfwPollEvents")) != 0) return 7;
        puts("Installed release client guard twice successfully before GLFW initialization");
    }
    init = (init_fn)GetProcAddress(library, "glfwInit");
    terminate = (terminate_fn)GetProcAddress(library, "glfwTerminate");
    poll = (poll_fn)GetProcAddress(library, "glfwPollEvents");
    wait = (wait_fn)GetProcAddress(library, "glfwWaitEventsTimeout");
    create = (create_fn)GetProcAddress(library, "glfwCreateWindow");
    hint = (hint_fn)GetProcAddress(library, "glfwWindowHint");
    destroy = (destroy_fn)GetProcAddress(library, "glfwDestroyWindow");
    hwnd = (hwnd_fn)GetProcAddress(library, "glfwGetWin32Window");
    attribute = (attribute_fn)GetProcAddress(library, "glfwGetWindowAttrib");
    if (!init || !terminate || !poll || !wait || !create || !hint || !destroy || !init()) return 3;
    hint(GLFW_CLIENT_API, GLFW_NO_API);
    hint(GLFW_VISIBLE, GLFW_FALSE);
    owned = create(64, 64, "CEconomy native regression", NULL, NULL);
    if (!owned) return 4;
    poll();
    if (!hwnd || !attribute) return 8;
    SetActiveWindow(hwnd(owned));
    if (!attribute(owned, GLFW_FOCUSED)) return 9;
    puts("PASS: the owned GLFW window still reports focus");

    // A non-GLFW HWND with an alien GLFW property models an attached input queue
    // exposing a different process's window. Its WndProc never reads this property.
    foreign = CreateWindowExW(0, L"STATIC", L"CEconomy foreign-window regression",
                             WS_POPUP, 0, 0, 64, 64, NULL, NULL, GetModuleHandleW(NULL), NULL);
    if (!foreign || !SetPropW(foreign, L"GLFW", (HANDLE)(uintptr_t)1)) return 5;
    SetActiveWindow(foreign);
    if (GetActiveWindow() != foreign) return 6;
    puts("Exercising active foreign HWND with invalid GLFW property (poll and timed wait)");
    fflush(stdout);
    for (i = 0; i < 1000; i++) {
        poll();
        wait(0.0001);
    }
    RemovePropW(foreign, L"GLFW");
    DestroyWindow(foreign);
    if (argc == 3) {
        int cross_result = cross_process(poll, wait);
        if (cross_result) return cross_result;
    }
    destroy(owned);
    terminate();
    FreeLibrary(library);
    puts("PASS: 1000 poll/wait pairs ignored the alien pointer; clean shutdown");
    return 0;
}
