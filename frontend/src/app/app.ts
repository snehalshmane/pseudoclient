import { Component } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { AssistantDrawer } from './features/assistant/assistant-drawer/assistant-drawer';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, AssistantDrawer],
  template: '<router-outlet /><app-assistant-drawer />',
})
export class App {}
