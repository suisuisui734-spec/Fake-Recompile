#include <jni.h>
#include <vulkan/vulkan.h>

#include <algorithm>
#include <cstdint>
#include <sstream>
#include <string>
#include <vector>

namespace {

std::string ResultName(VkResult result) {
    switch (result) {
        case VK_SUCCESS: return "VK_SUCCESS";
        case VK_INCOMPLETE: return "VK_INCOMPLETE";
        case VK_ERROR_INCOMPATIBLE_DRIVER: return "VK_ERROR_INCOMPATIBLE_DRIVER";
        case VK_ERROR_INITIALIZATION_FAILED: return "VK_ERROR_INITIALIZATION_FAILED";
        case VK_ERROR_OUT_OF_HOST_MEMORY: return "VK_ERROR_OUT_OF_HOST_MEMORY";
        case VK_ERROR_OUT_OF_DEVICE_MEMORY: return "VK_ERROR_OUT_OF_DEVICE_MEMORY";
        default: return "VkResult(" + std::to_string(static_cast<int>(result)) + ")";
    }
}

const char* DeviceTypeName(VkPhysicalDeviceType type) {
    switch (type) {
        case VK_PHYSICAL_DEVICE_TYPE_INTEGRATED_GPU: return "integrated";
        case VK_PHYSICAL_DEVICE_TYPE_DISCRETE_GPU: return "discrete";
        case VK_PHYSICAL_DEVICE_TYPE_VIRTUAL_GPU: return "virtual";
        case VK_PHYSICAL_DEVICE_TYPE_CPU: return "cpu";
        default: return "other";
    }
}

bool HasExtension(const std::vector<VkExtensionProperties>& extensions, const char* name) {
    return std::any_of(extensions.begin(), extensions.end(), [name](const auto& extension) {
        return std::string(extension.extensionName) == name;
    });
}

bool EnumerateExtensions(VkPhysicalDevice device, std::vector<VkExtensionProperties>& output) {
    uint32_t count = 0;
    VkResult result = vkEnumerateDeviceExtensionProperties(device, nullptr, &count, nullptr);
    if (result != VK_SUCCESS) return false;
    output.resize(count);
    if (count == 0) return true;
    result = vkEnumerateDeviceExtensionProperties(device, nullptr, &count, output.data());
    if (result != VK_SUCCESS && result != VK_INCOMPLETE) return false;
    output.resize(count);
    return true;
}

std::string ProbeDevices() {
    VkApplicationInfo appInfo{};
    appInfo.sType = VK_STRUCTURE_TYPE_APPLICATION_INFO;
    appInfo.pApplicationName = "Fake Recompile";
    appInfo.applicationVersion = 1;
    appInfo.pEngineName = "Device Capability Probe";
    appInfo.engineVersion = 1;
    appInfo.apiVersion = VK_API_VERSION_1_1;

    VkInstanceCreateInfo createInfo{};
    createInfo.sType = VK_STRUCTURE_TYPE_INSTANCE_CREATE_INFO;
    createInfo.pApplicationInfo = &appInfo;

    VkInstance instance = VK_NULL_HANDLE;
    const VkResult createResult = vkCreateInstance(&createInfo, nullptr, &instance);
    if (createResult != VK_SUCCESS) {
        return "Vulkan instance creation failed: " + ResultName(createResult);
    }

    std::ostringstream out;
    out << "Vulkan loader: available\n";

    uint32_t count = 0;
    VkResult result = vkEnumeratePhysicalDevices(instance, &count, nullptr);
    if (result != VK_SUCCESS || count == 0) {
        vkDestroyInstance(instance, nullptr);
        return result == VK_SUCCESS ? "No Vulkan physical devices reported"
                                    : "Device query failed: " + ResultName(result);
    }

    std::vector<VkPhysicalDevice> devices(count);
    result = vkEnumeratePhysicalDevices(instance, &count, devices.data());
    if (result != VK_SUCCESS && result != VK_INCOMPLETE) {
        vkDestroyInstance(instance, nullptr);
        return "Device enumeration failed: " + ResultName(result);
    }
    devices.resize(count);
    out << "Physical devices: " << devices.size() << "\n";

    for (size_t index = 0; index < devices.size(); ++index) {
        const VkPhysicalDevice device = devices[index];
        VkPhysicalDeviceProperties properties{};
        vkGetPhysicalDeviceProperties(device, &properties);

        out << "\n[GPU " << (index + 1) << "]\n";
        out << "Name: " << properties.deviceName << "\n";
        out << "Type: " << DeviceTypeName(properties.deviceType) << "\n";
        out << "Vendor ID: 0x" << std::hex << properties.vendorID
            << " Device ID: 0x" << properties.deviceID << std::dec << "\n";
        out << "API: " << VK_VERSION_MAJOR(properties.apiVersion) << "."
            << VK_VERSION_MINOR(properties.apiVersion) << "."
            << VK_VERSION_PATCH(properties.apiVersion) << "\n";
        out << "Driver version: " << properties.driverVersion << "\n";
        out << "Max image dimension 2D: " << properties.limits.maxImageDimension2D << "\n";
        out << "Max storage buffer range: " << properties.limits.maxStorageBufferRange << "\n";

        uint32_t queueCount = 0;
        vkGetPhysicalDeviceQueueFamilyProperties(device, &queueCount, nullptr);
        std::vector<VkQueueFamilyProperties> queues(queueCount);
        if (queueCount > 0) {
            vkGetPhysicalDeviceQueueFamilyProperties(device, &queueCount, queues.data());
        }
        for (uint32_t q = 0; q < queueCount; ++q) {
            const auto flags = queues[q].queueFlags;
            out << "Queue " << q << ": count=" << queues[q].queueCount
                << " graphics=" << ((flags & VK_QUEUE_GRAPHICS_BIT) != 0)
                << " compute=" << ((flags & VK_QUEUE_COMPUTE_BIT) != 0)
                << " transfer=" << ((flags & VK_QUEUE_TRANSFER_BIT) != 0) << "\n";
        }

        VkPhysicalDeviceMemoryProperties memory{};
        vkGetPhysicalDeviceMemoryProperties(device, &memory);
        for (uint32_t heap = 0; heap < memory.memoryHeapCount; ++heap) {
            const auto bytes = memory.memoryHeaps[heap].size;
            out << "Memory heap " << heap << ": " << (bytes / (1024ULL * 1024ULL))
                << " MiB deviceLocal="
                << ((memory.memoryHeaps[heap].flags & VK_MEMORY_HEAP_DEVICE_LOCAL_BIT) != 0)
                << "\n";
        }

        std::vector<VkExtensionProperties> extensions;
        if (EnumerateExtensions(device, extensions)) {
            out << "Device extensions: " << extensions.size() << "\n";
            const char* important[] = {
                "VK_KHR_swapchain",
                "VK_KHR_maintenance1",
                "VK_KHR_timeline_semaphore",
                "VK_EXT_descriptor_indexing",
                "VK_KHR_shader_float16_int8",
                "VK_KHR_8bit_storage",
                "VK_KHR_buffer_device_address",
                "VK_EXT_memory_budget",
                "VK_EXT_robustness2"
            };
            for (const char* name : important) {
                out << "  " << name << "=" << (HasExtension(extensions, name) ? "yes" : "no") << "\n";
            }
        } else {
            out << "Device extension enumeration failed\n";
        }

        VkPhysicalDeviceFeatures features{};
        vkGetPhysicalDeviceFeatures(device, &features);
        out << "Features: geometryShader=" << features.geometryShader
            << " tessellationShader=" << features.tessellationShader
            << " samplerAnisotropy=" << features.samplerAnisotropy
            << " textureCompressionETC2=" << features.textureCompressionETC2
            << " textureCompressionASTC_LDR=" << features.textureCompressionASTC_LDR
            << " shaderInt64=" << features.shaderInt64 << "\n";
    }

    vkDestroyInstance(instance, nullptr);
    return out.str();
}

}  // namespace

extern "C" JNIEXPORT jstring JNICALL
Java_org_fakerecompile_mediatek_VulkanNative_enumerate(JNIEnv* env, jobject /* thiz */) {
    const std::string report = ProbeDevices();
    return env->NewStringUTF(report.c_str());
}
