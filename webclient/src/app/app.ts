import { Component } from '@angular/core';
import { ServerInfo } from '../generated/api';

@Component({
  selector: 'app-root',
  templateUrl: './app.html',
})
export class App {
  protected readonly server: ServerInfo = { name: 'Puffin test server' };
}
