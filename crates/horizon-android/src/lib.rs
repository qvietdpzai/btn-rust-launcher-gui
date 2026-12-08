//! Android host for Horizon (`docs/android-port.md`, M1).
//!
//! winit's `NativeActivity` entry, a wgpu surface on Vulkan or GLES, and one frame cleared to a
//! colour: enough for a device to show the port running before the game starts here (M2).
//!
//! Built as a `cdylib` for `aarch64-linux-android`; `AndroidManifest.xml` names this library
//! (`android.app.lib_name = horizon_android`) and runs it as `android.app.NativeActivity`.
#![allow(unsafe_code)] // `android_main` is the entry `android-activity`'s glue calls by symbol.

#[cfg(target_os = "android")]
mod host {
    use std::sync::Arc;

    use winit::application::ApplicationHandler;
    use winit::event::WindowEvent;
    use winit::event_loop::{ActiveEventLoop, EventLoop};
    use winit::platform::android::activity::AndroidApp;
    use winit::platform::android::EventLoopBuilderExtAndroid;
    use winit::window::{Window, WindowId};

    /// The colour one frame clears to. A grass green, so a drawn frame reads differently from a
    /// window that never got one.
    const CLEAR: wgpu::Color = wgpu::Color {
        r: 0.24,
        g: 0.62,
        b: 0.32,
        a: 1.0,
    };

    /// The Android entry: `android-activity`'s NativeActivity glue calls it on the main thread.
    #[unsafe(no_mangle)]
    pub fn android_main(app: AndroidApp) {
        let event_loop = match EventLoop::builder().with_android_app(app).build() {
            Ok(event_loop) => event_loop,
            Err(e) => {
                log_line(&format!("Horizon Android: no event loop: {e}"));
                return;
            }
        };
        let mut app = Host::default();
        if let Err(e) = event_loop.run_app(&mut app) {
            log_line(&format!("Horizon Android: the event loop stopped: {e}"));
        }
    }

    /// A line on logcat, where a device's `adb logcat` reads it. No logger crate for M1.
    fn log_line(line: &str) {
        eprintln!("{line}");
    }

    #[derive(Default)]
    struct Host {
        gpu: Option<Gpu>,
    }

    /// The window, its surface and the device that draws into it.
    struct Gpu {
        window: Arc<Window>,
        surface: wgpu::Surface<'static>,
        device: wgpu::Device,
        queue: wgpu::Queue,
        config: wgpu::SurfaceConfiguration,
    }

    impl Gpu {
        fn new(window: Arc<Window>) -> Option<Self> {
            let instance = wgpu::Instance::new(
                wgpu::InstanceDescriptor::new_with_display_handle(Box::new(window.clone())),
            );
            let surface = match instance.create_surface(window.clone()) {
                Ok(surface) => surface,
                Err(e) => {
                    log_line(&format!("Horizon Android: no surface: {e}"));
                    return None;
                }
            };
            let adapter = match pollster::block_on(instance.request_adapter(
                &wgpu::RequestAdapterOptions {
                    power_preference: wgpu::PowerPreference::HighPerformance,
                    compatible_surface: Some(&surface),
                    force_fallback_adapter: false,
                    ..Default::default()
                },
            )) {
                Ok(adapter) => adapter,
                Err(e) => {
                    log_line(&format!("Horizon Android: no adapter: {e}"));
                    return None;
                }
            };
            let info = adapter.get_info();
            log_line(&format!(
                "Horizon Android: adapter {} ({:?}, {})",
                info.name, info.backend, info.driver
            ));
            let (device, queue) = match pollster::block_on(
                adapter.request_device(&wgpu::DeviceDescriptor {
                    label: Some("Horizon Android device"),
                    required_features: wgpu::Features::empty(),
                    required_limits: adapter.limits(),
                    memory_hints: wgpu::MemoryHints::MemoryUsage,
                    ..Default::default()
                }),
            ) {
                Ok(device) => device,
                Err(e) => {
                    log_line(&format!("Horizon Android: no device: {e}"));
                    return None;
                }
            };
            let size = window.inner_size();
            let caps = surface.get_capabilities(&adapter);
            // An sRGB surface when the device offers one, so the clear colour is the colour.
            let format = caps
                .formats
                .iter()
                .copied()
                .find(wgpu::TextureFormat::is_srgb)
                .or_else(|| caps.formats.first().copied())?;
            let config = wgpu::SurfaceConfiguration {
                usage: wgpu::TextureUsages::RENDER_ATTACHMENT,
                format,
                width: size.width.max(1),
                height: size.height.max(1),
                present_mode: wgpu::PresentMode::Fifo,
                desired_maximum_frame_latency: 2,
                alpha_mode: caps.alpha_modes.first().copied()?,
                view_formats: vec![],
                color_space: wgpu::SurfaceColorSpace::default(),
            };
            surface.configure(&device, &config);
            Some(Self {
                window,
                surface,
                device,
                queue,
                config,
            })
        }

        fn resize(&mut self, width: u32, height: u32) {
            let max = self.device.limits().max_texture_dimension_2d;
            self.config.width = width.clamp(1, max);
            self.config.height = height.clamp(1, max);
            self.surface.configure(&self.device, &self.config);
            self.draw();
        }

        /// One frame, cleared to [`CLEAR`], then presented. A surface that went away is
        /// reconfigured instead.
        fn draw(&mut self) {
            let frame = match self.surface.get_current_texture() {
                wgpu::CurrentSurfaceTexture::Success(frame)
                | wgpu::CurrentSurfaceTexture::Suboptimal(frame) => frame,
                wgpu::CurrentSurfaceTexture::Outdated | wgpu::CurrentSurfaceTexture::Lost => {
                    self.surface.configure(&self.device, &self.config);
                    return;
                }
                _ => return,
            };
            let view = frame.texture.create_view(&Default::default());
            let mut encoder = self
                .device
                .create_command_encoder(&wgpu::CommandEncoderDescriptor {
                    label: Some("Horizon Android frame"),
                });
            drop(encoder.begin_render_pass(&wgpu::RenderPassDescriptor {
                label: Some("Horizon Android clear"),
                color_attachments: &[Some(wgpu::RenderPassColorAttachment {
                    view: &view,
                    depth_slice: None,
                    resolve_target: None,
                    ops: wgpu::Operations {
                        load: wgpu::LoadOp::Clear(CLEAR),
                        store: wgpu::StoreOp::Store,
                    },
                })],
                ..Default::default()
            }));
            self.queue.submit([encoder.finish()]);
            self.queue.present(frame);
        }
    }

    impl ApplicationHandler for Host {
        fn resumed(&mut self, event_loop: &ActiveEventLoop) {
            if self.gpu.is_some() {
                return;
            }
            let window = match event_loop.create_window(Window::default_attributes()) {
                Ok(window) => Arc::new(window),
                Err(e) => {
                    log_line(&format!("Horizon Android: no window: {e}"));
                    event_loop.exit();
                    return;
                }
            };
            match Gpu::new(window.clone()) {
                Some(mut gpu) => {
                    gpu.draw();
                    self.gpu = Some(gpu);
                }
                None => event_loop.exit(),
            }
        }

        fn window_event(
            &mut self,
            event_loop: &ActiveEventLoop,
            _window_id: WindowId,
            event: WindowEvent,
        ) {
            match event {
                WindowEvent::CloseRequested => event_loop.exit(),
                WindowEvent::Resized(size) => {
                    if let Some(gpu) = &mut self.gpu {
                        gpu.resize(size.width, size.height);
                    }
                }
                WindowEvent::RedrawRequested => {
                    if let Some(gpu) = &mut self.gpu {
                        gpu.draw();
                    }
                }
                _ => {}
            }
        }
    }
}

#[cfg(target_os = "android")]
pub use host::android_main;
