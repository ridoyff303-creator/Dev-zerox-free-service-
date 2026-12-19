-- CYBER PANEL SAFE MODE
-- Basic settings and error handling for your own app.

local Safe = {
    enabled = true,
    version = "1.0"
}

function Safe.on()
    Safe.enabled = true
    return true
end

function Safe.off()
    Safe.enabled = false
    return true
end

function Safe.isEnabled()
    return Safe.enabled
end

function Safe.run(callback)
    if not Safe.enabled then
        return false, "Safe mode is OFF"
    end
    if type(callback) ~= "function" then
        return false, "Expected a function"
    end

    local ok, result = pcall(callback)
    if not ok then
        return false, tostring(result)
    end
    return true, result
end

return Safe
