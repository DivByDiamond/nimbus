#version 330
#extension GL_ARB_separate_shader_objects : require
layout(location = 0) in vec3 Position;
layout(std140) uniform CloudShading {
    mat4 viewProj;
    vec4 lightDir;
    vec4 sun;
    vec4 skyTop;
    vec4 skyBottom;
    vec4 haze;
    vec4 params;
    vec4 misc;
    vec4 misc2;
};
layout(location = 0) out vec3 v_dir;
void main() {
    v_dir = Position;
    gl_Position = viewProj * vec4(Position, 1.0);
    gl_Position.z = 0.0;
}
