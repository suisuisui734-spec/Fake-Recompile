#include <jni.h>
#include <vulkan/vulkan.h>

#include <sstream>
#include <string>
#include <vector>

namespace {

std::string VkResultName(VkResult result) {
    switch (result) {
        case VK_SUCCESS: return "VK_SUCCESS";
        case VK_INCOMPLETE: return "VK_INCOMPLETE";
        case VK_ERROR_INCOMPATIBLE_DRIVER: return "VK_ERROR_INCOMPATIBLE_DRIVER";
        case VK_ERROR_INITIALIZATION_FAILED: return "VK_ERROR_INITIALIZATION_FAILED";
        default: return "VkResult(" + std::to_string(static_cast<int>(result)) + ")";
    }
}

std::string EnumerateVulkanDevices() {
    VkApplicationInfo app_info{};
    app_info.sType = VK_STRUCTURE_TYPE_APPLICATION_INFO;
    app_info.pApplicationName = "Fake Recompile";
    app_info.applicationVersion = 1;
    app_info.pEngineName = "Capability Probe";
    app_info.engineVersion = 1;
    app_info.apiVersion = VK_API_VERSION_1_0;

    VkInstanceCreateInfo create_info{};
    create_info.sType = VK_STRUCTURE_TYPE_INSTANCE_CREATE_INFO;
    create_info.pApplicationInfo = &app_info;

    VkInstance instance = VK_NULL_HANDLE;
    const VkResult create_result = vkCreateInstance(&create_info, nullptr, &instance);
    if (create_result != VK_SUCCESS) {
        return "Vulkan instance creation failed: " + VkResultName(create_result);
    }

    uint32_t device_count = 0;
    VkResult result = vkEnumeratePhysicalDevices(instance, &device_count, nullptr);
    if (result != VK_SUCCESS || device_count == 0) {
        vkDestroyInstance(instance, nullptr);
        return result == VK_SUCCESS ? "No Vulkan physical devices reported"
                                    : "Physical-device query failed: " + VkResultName(result);
    }

    std::vector<VkPhysicalDevice> devices(device_count);
    result = vkEnumeratePhysicalDevices(instance, &device_count, devices.data());
    if (result != VK_SUCCESS && result != VK_INCOMPLETE) {
        vkDestroyInstance(instance, nullptr);
        return "Physical-device enumeration failed: " + VkResultName(result);
    }

    std::ostringstream output;
    output << "Vulkan loader: available\n";
    output << "Physical devices: " << device_count << "\n";
    for (uint32_t i = 0; i < device_count; ++i) {
        VkPhysicalDeviceProperties properties{};
        vkGetPhysicalDeviceProperties(devices[i], &properties);
        output << "GPU " << (i + 1) << ": " << properties.deviceName << "\n";
        output << "Vendor ID: 0x" << std::hex << properties.vendorID << std::dec << "\n";
        output << "Device ID: 0x" << std::hex << properties.deviceID << std::dec << "\n";
        output << "API version: " << VK_VERSION_MAJOR(properties.apiVersion) << "."
               << VK_VERSION_MINOR(properties.apiVersion) << "."
               << VK_VERSION_PATCH(properties.apiVersion) << "\n";
        output << "Driver version: " << properties.driverVersion << "\n";
    }

    vkDestroyInstance(instance, nullptr);
    return output.str();
}

}  // namespace

extern "C" JNIEXPORT jstring JNICALL
Java_org_fakerecompile_mediatek_VulkanNative_enumerate(JNIEnv* env, jobject /* thiz */) {
    const std::string result = EnumerateVulkanDevices();
    return env->NewStringUTF(result.c_str());
}
