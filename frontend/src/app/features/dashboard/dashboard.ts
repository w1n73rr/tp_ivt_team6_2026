import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { MaterialsShell } from '../materials/materials-shell';
import { FigmaIcon } from '../materials/figma-icon';

@Component({
  selector: 'app-dashboard',
  imports: [RouterLink, MaterialsShell, FigmaIcon],
  templateUrl: './dashboard.html',
  styleUrl: './dashboard.scss',
})
export class Dashboard {}
